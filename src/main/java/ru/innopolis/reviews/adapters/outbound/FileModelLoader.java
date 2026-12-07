package ru.innopolis.reviews.adapters.outbound;

import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public final class FileModelLoader {
    public Map<String, Double> load(Path path) throws IOException {
        try (ObjectInputStream input = new ObjectInputStream(Files.newInputStream(path))) {
            // Читаем формат прототипа и разрешаем только классы, необходимые для таблицы весов.
            input.setObjectInputFilter(ObjectInputFilter.Config.createFilter(
                    "java.util.HashMap;java.util.LinkedHashMap;java.util.Map$Entry;"
                            + "java.lang.String;java.lang.Double;java.lang.Number;!*"));
            Object object = input.readObject();
            if (!(object instanceof Map<?, ?> source) || source.isEmpty()) {
                throw new IOException("Model must contain a non-empty Map<String, Double>");
            }
            Map<String, Double> weights = new HashMap<>();
            for (Map.Entry<?, ?> entry : source.entrySet()) {
                if (!(entry.getKey() instanceof String word) || word.isBlank()
                        || !(entry.getValue() instanceof Double weight)
                        || !Double.isFinite(weight)) {
                    throw new IOException("Invalid model entry");
                }
                weights.put(word, weight);
            }
            return Map.copyOf(weights);
        } catch (ClassNotFoundException exception) {
            throw new IOException("Cannot read model class", exception);
        }
    }
}
