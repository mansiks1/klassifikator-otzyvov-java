package ru.innopolis.reviews.adapters.inbound;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Map;
import ru.innopolis.reviews.application.ClassifyReview;
import ru.innopolis.reviews.domain.ClassificationResult;
import ru.innopolis.reviews.domain.EventLogger;

public final class ReviewHttpHandler implements HttpHandler {
    private final ClassifyReview useCase;
    private final ObjectMapper json;
    private final EventLogger logger;
    private final int maxRequestBytes;

    public ReviewHttpHandler(ClassifyReview useCase, ObjectMapper json,
                             EventLogger logger, int maxRequestBytes) {
        this.useCase = useCase;
        this.json = json;
        this.logger = logger;
        this.maxRequestBytes = maxRequestBytes;
    }

    @Override
    public void handle(HttpExchange exchange) {
        try {
            process(exchange);
        } catch (IOException exception) {
            logger.error("HTTP response could not be sent", exception);
        } finally {
            exchange.close();
        }
    }

    private void process(HttpExchange exchange) throws IOException {
        if (!"/classify".equals(exchange.getRequestURI().getPath())) {
            send(exchange, 404, Map.of("error", "Endpoint not found"));
            return;
        }
        if (!"POST".equals(exchange.getRequestMethod())) {
            exchange.getResponseHeaders().set("Allow", "POST");
            send(exchange, 405, Map.of("error", "Use POST"));
            return;
        }
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null
                || !"application/json".equalsIgnoreCase(contentType.split(";", 2)[0].trim())) {
            send(exchange, 415, Map.of("error", "Content-Type must be application/json"));
            return;
        }

        byte[] body;
        try (InputStream input = exchange.getRequestBody()) {
            // Один байт сверх лимита позволяет отличить допустимое тело от слишком большого.
            body = input.readNBytes(maxRequestBytes + 1);
        } catch (IOException exception) {
            send(exchange, 400, Map.of("error", "Cannot read request body"));
            return;
        }
        if (body.length > maxRequestBytes) {
            send(exchange, 413, Map.of("error", "Request body is too large"));
            return;
        }

        int status;
        Map<String, String> response;
        try {
            // HTTP-адаптер разбирает JSON. Сценарий получает обычную строку.
            String text = parseText(body);
            ClassificationResult result = useCase.execute(text);
            status = 200;
            response = Map.of("sentiment", result.sentiment().value());
        } catch (JsonProcessingException | IllegalArgumentException exception) {
            status = 400;
            response = Map.of("error", "Expected JSON with one non-blank string field 'text'");
        } catch (RuntimeException exception) {
            logger.error("Review processing failed", exception);
            status = 500;
            response = Map.of("error", "Cannot process or save review");
        }
        send(exchange, status, response);
    }

    private String parseText(byte[] body) throws IOException {
        JsonNode request = json.readTree(body);
        if (request == null || !request.isObject() || request.size() != 1
                || !request.has("text") || !request.get("text").isTextual()) {
            throw new IllegalArgumentException("Invalid request structure");
        }
        return request.get("text").textValue();
    }

    private void send(HttpExchange exchange, int status, Map<String, String> response)
            throws IOException {
        byte[] body = json.writeValueAsBytes(response);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(body);
        }
    }
}
