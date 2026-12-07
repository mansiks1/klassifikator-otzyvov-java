package ru.innopolis.reviews.adapters.outbound;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.FileHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;
import ru.innopolis.reviews.domain.EventLogger;

public final class JulEventLogger implements EventLogger, AutoCloseable {
    private final Logger logger = Logger.getLogger("review-service");
    private final FileHandler handler;

    public JulEventLogger(Path path, Level level) throws IOException {
        Files.createDirectories(path.toAbsolutePath().getParent());
        handler = new FileHandler(path.toString().replace("%", "%%"), true);
        handler.setEncoding(StandardCharsets.UTF_8.name());
        handler.setFormatter(new SimpleFormatter());
        handler.setLevel(level);
        logger.setUseParentHandlers(false);
        logger.setLevel(level);
        logger.addHandler(handler);
    }

    @Override
    public void info(String message) {
        logger.info(message);
    }

    @Override
    public void error(String message, Exception cause) {
        // Текст запроса не попадает в лог даже через сообщение JSON-парсера.
        logger.log(Level.SEVERE, "{0}; type={1}",
                new Object[]{message, cause.getClass().getSimpleName()});
    }

    @Override
    public void close() {
        logger.removeHandler(handler);
        handler.close();
    }
}
