import java.io.ObjectOutputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/** Reproduces the bundled demonstration model in the prototype's binary format. */
public final class CreateDemoModel {
    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            throw new IllegalArgumentException("Usage: CreateDemoModel.java weights.properties model.bin");
        }
        Properties source = new Properties();
        try (Reader reader = Files.newBufferedReader(Path.of(args[0]), StandardCharsets.UTF_8)) {
            source.load(reader);
        }
        Map<String, Double> weights = new HashMap<>();
        for (String word : source.stringPropertyNames()) {
            weights.put(word, Double.valueOf(source.getProperty(word)));
        }
        try (ObjectOutputStream output = new ObjectOutputStream(Files.newOutputStream(Path.of(args[1])))) {
            output.writeObject(weights);
        }
    }
}
