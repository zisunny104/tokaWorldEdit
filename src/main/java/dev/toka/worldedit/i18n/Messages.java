package dev.toka.worldedit.i18n;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.CompletionException;
import java.nio.file.FileSystemException;
import java.io.UncheckedIOException;
import cn.nukkit.utils.Config;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Plugin-local language catalogues. No external plugin or global core translations required.
 * Bundled texts always come from the jar; {@code lang/<locale>.yml} only holds the entries an owner changed.
 * {@code lang/default/} is a copy of the bundled files for reference, rewritten on every start.
 */
public final class Messages {
    private static final Pattern ARGUMENT = Pattern.compile("\\$\\{(\\d+)}");
    private static volatile Map<String, String> current = bundled("en_US");
    private Messages() { }

    /** "auto" or no value follows the language of the server core; anything else is used as written. */
    public static String locale(String configured, String coreLanguage) {
        if (configured != null && !configured.isBlank() && !configured.equalsIgnoreCase("auto")) return configured;
        return switch (coreLanguage == null ? "" : coreLanguage) {
            case "cht" -> "zh_TW";
            case "chs" -> "zh_CN";
            case "jpn" -> "ja_JP";
            case "kor" -> "ko_KR";
            case "deu" -> "de_DE";
            case "spa" -> "es_ES";
            case "rus" -> "ru_RU";
            default -> "en_US";
        };
    }

    public static synchronized void configure(Path folder, String language, Consumer<String> warn) {
        String locale = language == null ? "en_US" : language.replace('-', '_');
        if (!locale.matches("[a-z]{2}_[A-Z]{2}")) {
            warn.accept("Invalid language: " + language + "; using en_US");
            locale = "en_US";
        }
        Map<String, String> next = new HashMap<>(bundled("en_US"));
        try {
            Path directory = folder.resolve("lang");
            writeReference(directory.resolve("default"));
            overlay(next, directory.resolve("en_US.yml"), warn);
            next.putAll(bundled(locale));
            overlay(next, directory.resolve(locale + ".yml"), warn);
        } catch (Exception e) { warn.accept("Cannot load language files: " + e.getMessage()); }
        current = Map.copyOf(next);
    }

    private static void writeReference(Path directory) throws IOException {
        Files.createDirectories(directory);
        byte[] note = ("# Reference only, rewritten on every start. To change a text, copy that line\n"
                + "# into the file of the same name one folder up.\n").getBytes(StandardCharsets.UTF_8);
        for (String name : new String[]{"en_US", "zh_TW"}) {
            try (InputStream stream = Messages.class.getResourceAsStream("/lang/" + name + ".yml")) {
                if (stream == null) continue;
                var content = new ByteArrayOutputStream();
                content.write(note);
                stream.transferTo(content);
                Files.write(directory.resolve(name + ".yml"), content.toByteArray());
            }
        }
    }

    private static void overlay(Map<String, String> target, Path file, Consumer<String> warn) {
        if (!Files.isRegularFile(file)) return;
        try (InputStream stream = Files.newInputStream(file)) { target.putAll(read(stream)); }
        catch (Exception e) { warn.accept("Cannot read " + file.getFileName() + ": " + e.getMessage()); }
    }

    private static Map<String, String> bundled(String locale) {
        try (InputStream stream = Messages.class.getResourceAsStream("/lang/" + locale + ".yml")) {
            return stream == null ? Map.of() : read(stream);
        } catch (Exception e) { return Map.of(); }
    }

    private static Map<String, String> read(InputStream stream) {
        Config config = new Config(Config.YAML);
        if (!config.load(stream)) throw new IllegalArgumentException("Invalid language YAML");
        Map<String, String> values = new HashMap<>();
        config.getAll().forEach((key, value) -> {
            if (value instanceof String) values.put(key, (String)value);
        });
        return values;
    }

    /** A chat line for a player: the configurable prefix and the text of the key. */
    public static String chat(String key, Object... values) { return prefixed(text(key, values)); }

    public static String prefixed(String message) { return current.getOrDefault("prefix", "") + message; }

    /** What to tell a player about a failure: no wrapper class names and no server file paths. */
    public static String reason(Throwable error) {
        while ((error instanceof CompletionException || error instanceof ExecutionException || error instanceof UncheckedIOException)
                && error.getCause() != null) error = error.getCause();
        if (error instanceof NumberFormatException) return text("error.number");
        if (error instanceof FileSystemException) return text("error.file");
        String message = error.getMessage();
        return message == null ? error.getClass().getSimpleName() : message;
    }

    public static String text(String key, Object... values) {
        String template = current.getOrDefault(key, key);
        Matcher matcher = ARGUMENT.matcher(template);
        StringBuffer output = new StringBuffer();
        while (matcher.find()) {
            int index;
            try { index = Integer.parseInt(matcher.group(1)); }
            catch (NumberFormatException e) { continue; }
            String value = index < values.length ? String.valueOf(values[index]) : matcher.group();
            matcher.appendReplacement(output, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(output);
        return output.toString();
    }
}
