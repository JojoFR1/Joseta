package dev.jojofr.joseta.utils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the {@code .env} file. A real environment variable with the same name always win.
 * <p>
 * In debug mode, {@code _DEV} is appended to every key. Values can be quoted, but must fit on a single line.
 */
public class Env {
    private final Map<String, String> values;
    private final String suffix;
    
    private Env(Map<String, String> values, boolean debug) {
        this.values = values;
        this.suffix = debug ? "_DEV" : "";
    }
    
    /** Loads the given file. It can be missing if everything is provided by real environment variables. */
    public static Env load(Path file, boolean debug) throws IOException {
        return parse(Files.exists(file) ? Files.readAllLines(file) : List.of(), debug);
    }
    
    static Env parse(List<String> lines, boolean debug) {
        Map<String, String> values = new HashMap<>();
        int number = 0;
        for (String line : lines) {
            number++;
            line = line.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            
            int separator = line.indexOf('=');
            if (separator <= 0) throw new IllegalArgumentException("Malformed line " + number + " in the .env file, expected KEY=value.");
            
            String key = line.substring(0, separator).strip();
            values.put(key, parseValue(key, line.substring(separator + 1).strip()));
        }
        
        return new Env(values, debug);
    }
    
    private static String parseValue(String key, String value) {
        if (value.startsWith("\"") || value.startsWith("'")) {
            char quote = value.charAt(0);
            int end = value.indexOf(quote, 1);
            while (end > 0 && value.charAt(end - 1) == '\\') end = value.indexOf(quote, end + 1);
            
            if (end < 0) throw new IllegalArgumentException("Unclosed quote in the .env file. Key: " + key);
            return value.substring(1, end);
        }
        
        int comment = value.indexOf(" #");
        return comment < 0 ? value : value.substring(0, comment).trim();
    }
    
    /** Return the value of the key, or {@code null} if it is not set anywhere. */
    public String get(String key) {
        String fullKey = key + suffix;
        String value = System.getenv(fullKey);
        return value != null ? value : values.get(fullKey);
    }
}
