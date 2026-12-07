package ru.innopolis.reviews.adapters.outbound;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import ru.innopolis.reviews.domain.ClassificationResult;
import ru.innopolis.reviews.domain.ResultRepository;
import ru.innopolis.reviews.domain.ResultStorageException;

public final class FileResultRepository implements ResultRepository {
    private final Path path;
    private final ObjectMapper json;

    public FileResultRepository(Path path, ObjectMapper json) throws IOException {
        this.path = path;
        this.json = json;
        Files.createDirectories(path.toAbsolutePath().getParent());
        // Проверяем доступность файла при запуске, не удаляя старые результаты.
        try (BufferedWriter writer = openWriter()) {
            writer.flush();
        }
    }

    // Потоки одного сервера по очереди дописывают по одной JSON-строке.
    @Override
    public synchronized void save(ClassificationResult result) {
        try (BufferedWriter writer = openWriter()) {
            writer.write(json.writeValueAsString(Map.of("sentiment", result.sentiment().value())));
            writer.newLine();
        } catch (IOException exception) {
            throw new ResultStorageException("Cannot save classification result", exception);
        }
    }

    private BufferedWriter openWriter() throws IOException {
        return Files.newBufferedWriter(path, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }
}
