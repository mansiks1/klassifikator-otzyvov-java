package ru.innopolis.reviews.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ru.innopolis.reviews.adapters.inbound.ReviewHttpHandler;
import ru.innopolis.reviews.adapters.outbound.FileModelLoader;
import ru.innopolis.reviews.adapters.outbound.FileResultRepository;
import ru.innopolis.reviews.adapters.outbound.JulEventLogger;
import ru.innopolis.reviews.application.ClassifyReview;
import ru.innopolis.reviews.domain.ReviewClassifier;

class ReviewServiceIT {
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5)).build();
    private static final String POSITIVE_REVIEW = "{\"text\":\"отличный товар\"}";
    private static final String NEGATIVE_REVIEW = "{\"text\":\"плохой товар\"}";
    private static final String POSITIVE_RESULT = "{\"sentiment\":\"positive\"}";
    private static final String NEGATIVE_RESULT = "{\"sentiment\":\"negative\"}";

    @TempDir
    Path tempDirectory;

    private HttpServer server;
    private ExecutorService executor;
    private JulEventLogger logger;
    private Path results;
    private Path logFile;

    @BeforeEach
    void startHttpService() throws IOException {
        var json = new ObjectMapper(JsonFactory.builder()
                .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build())
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        results = tempDirectory.resolve("results.jsonl");
        logFile = tempDirectory.resolve("service.log");

        var weights = new FileModelLoader().load(Path.of("model", "demo-model.bin"));
        var classifier = new ReviewClassifier(weights, 0);
        var repository = new FileResultRepository(results, json);
        logger = new JulEventLogger(logFile, Level.INFO);
        var useCase = new ClassifyReview(classifier, repository, logger);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        executor = Executors.newFixedThreadPool(4);
        server.setExecutor(executor);
        server.createContext("/", new ReviewHttpHandler(useCase, json, logger, 65_536));
        server.start();
    }

    @AfterEach
    void stopHttpService() throws InterruptedException {
        if (server != null) {
            server.stop(0);
        }
        try {
            if (executor != null) {
                executor.shutdownNow();
                assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));
            }
        } finally {
            if (logger != null) {
                logger.close();
            }
        }
    }

    @Test
    void validRequestReturnsJsonAndAppendsToExistingResults() throws Exception {
        Files.writeString(results, NEGATIVE_RESULT + System.lineSeparator());

        var response = send(POSITIVE_REVIEW);

        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
        assertEquals(POSITIVE_RESULT, response.body());
        assertEquals(List.of(NEGATIVE_RESULT, POSITIVE_RESULT), Files.readAllLines(results));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"text\":42}", "{\"text\":\"   \"}", "{\"text\":"})
    void invalidRequestReturns400WithoutWritingResults(String body) throws Exception {
        var response = send(body);

        assertEquals(400, response.statusCode());
        assertTrue(new ObjectMapper().readTree(response.body()).has("error"));
        assertTrue(Files.readAllLines(results).isEmpty());
    }

    @Test
    void storageFailureReturns500AndRecordsTheError() throws Exception {
        Files.delete(results);
        Files.createDirectory(results);

        var response = send(POSITIVE_REVIEW);

        assertEquals(500, response.statusCode());
        assertTrue(new ObjectMapper().readTree(response.body()).has("error"));
        assertTrue(Files.readString(logFile).contains("ResultStorageException"));
    }

    @Test
    void reviewTextAndSyntheticContactMarkerDoNotAppearInTheLog() throws Exception {
        String contactMarker = "qa-contact@example.invalid";
        String rawReview = "текст с контактом " + contactMarker;
        String body = new ObjectMapper().writeValueAsString(Map.of("text", rawReview));

        var response = send(body);

        assertEquals(200, response.statusCode());
        String events = Files.readString(logFile);
        assertTrue(events.contains("Review classified: negative"));
        assertFalse(events.contains(rawReview));
        assertFalse(events.contains(contactMarker));
    }

    @Test
    void concurrentRequestsWriteOneCompleteLinePerSuccessfulReview() throws Exception {
        int requestsPerSentiment = 12;

        var responses = IntStream.range(0, 2 * requestsPerSentiment)
                .mapToObj(index -> CLIENT.sendAsync(
                        request(index < requestsPerSentiment ? POSITIVE_REVIEW : NEGATIVE_REVIEW),
                        HttpResponse.BodyHandlers.ofString()))
                .toList();
        CompletableFuture.allOf(responses.toArray(CompletableFuture<?>[]::new))
                .get(25, TimeUnit.SECONDS);

        assertTrue(responses.stream().map(CompletableFuture::join)
                .allMatch(response -> response.statusCode() == 200));
        var rows = Files.readAllLines(results);
        assertEquals(2 * requestsPerSentiment, rows.size());
        assertEquals(requestsPerSentiment, Collections.frequency(rows, POSITIVE_RESULT));
        assertEquals(requestsPerSentiment, Collections.frequency(rows, NEGATIVE_RESULT));
    }

    private HttpResponse<String> send(String body) throws IOException, InterruptedException {
        return CLIENT.send(request(body), HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest request(String body) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/classify"))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }
}
