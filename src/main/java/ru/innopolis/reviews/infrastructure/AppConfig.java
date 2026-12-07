package ru.innopolis.reviews.infrastructure;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.logging.Level;

public record AppConfig(String host, int port, int threads, int backlog,
                        int stopDelaySeconds, int maxRequestBytes, double threshold,
                        Path modelPath, Path resultsPath, Path logPath, Level logLevel) {
    public static AppConfig load(Path file) throws IOException {
        Properties values = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            values.load(reader);
        }
        // Относительные пути отсчитываются от файла настроек, чтобы запуск не зависел от текущей папки.
        Path base = file.toAbsolutePath().normalize().getParent();
        int port = integer(values, "server.port");
        int threads = integer(values, "server.threads");
        int backlog = integer(values, "server.backlog");
        int stopDelay = integer(values, "server.stopDelaySeconds");
        int maxBytes = integer(values, "request.maxBytes");
        double threshold = Double.parseDouble(required(values, "classifier.threshold"));
        if (port < 1 || port > 65535 || threads < 1 || backlog < 0 || stopDelay < 0
                || maxBytes < 1 || maxBytes == Integer.MAX_VALUE || !Double.isFinite(threshold)) {
            throw new IllegalArgumentException("Invalid numeric configuration");
        }
        Path model = resolve(base, values, "model.path");
        Path results = resolve(base, values, "results.path");
        Path log = resolve(base, values, "log.path");
        if (model.equals(results) || model.equals(log) || results.equals(log)) {
            throw new IllegalArgumentException("Model, results and log paths must be different");
        }
        return new AppConfig(required(values, "server.host"), port, threads, backlog,
                stopDelay, maxBytes, threshold, model, results, log,
                Level.parse(required(values, "log.level")));
    }

    private static String required(Properties values, String name) {
        String value = values.getProperty(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing configuration: " + name);
        }
        return value.trim();
    }

    private static int integer(Properties values, String name) {
        return Integer.parseInt(required(values, name));
    }

    private static Path resolve(Path base, Properties values, String name) {
        return base.resolve(required(values, name)).normalize();
    }
}
