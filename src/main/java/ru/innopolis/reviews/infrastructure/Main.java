package ru.innopolis.reviews.infrastructure;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;
import ru.innopolis.reviews.adapters.inbound.ReviewHttpHandler;
import ru.innopolis.reviews.adapters.outbound.FileModelLoader;
import ru.innopolis.reviews.adapters.outbound.FileResultRepository;
import ru.innopolis.reviews.adapters.outbound.JulEventLogger;
import ru.innopolis.reviews.application.ClassifyReview;
import ru.innopolis.reviews.domain.ReviewClassifier;

public final class Main {
    public static void main(String[] args) {
        try {
            if (args.length != 1) {
                throw new IllegalArgumentException("Pass the path to application.properties");
            }
            start(AppConfig.load(Path.of(args[0])));
        } catch (Exception exception) {
            Logger.getLogger("startup").log(Level.SEVERE,
                    "Service could not start: " + exception.getMessage());
            System.exit(1);
        }
    }

    private static void start(AppConfig config) throws Exception {
        ObjectMapper json = new ObjectMapper(JsonFactory.builder()
                .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build());
        json.enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        // Модель загружается один раз. Все запросы используют общий неизменяемый словарь.
        ReviewClassifier classifier = new ReviewClassifier(
                new FileModelLoader().load(config.modelPath()), config.threshold());
        FileResultRepository repository = new FileResultRepository(config.resultsPath(), json);
        JulEventLogger logger = new JulEventLogger(config.logPath(), config.logLevel());
        ExecutorService executor = Executors.newFixedThreadPool(config.threads());
        HttpServer server = null;
        try {
            server = HttpServer.create(new InetSocketAddress(config.host(), config.port()),
                    config.backlog());
            server.setExecutor(executor);
            // Здесь связываем сценарий с конкретными адаптерами хранения и логирования.
            ClassifyReview useCase = new ClassifyReview(classifier, repository, logger);
            server.createContext("/", new ReviewHttpHandler(useCase, json, logger,
                    config.maxRequestBytes()));
            HttpServer runningServer = server;
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                runningServer.stop(config.stopDelaySeconds());
                executor.shutdown();
                logger.info("Service stopped");
                logger.close();
            }));
            server.start();
            logger.info("Service started at http://" + config.host() + ":" + config.port());
        } catch (Exception exception) {
            if (server != null) {
                server.stop(0);
            }
            executor.shutdownNow();
            logger.close();
            throw exception;
        }
    }
}
