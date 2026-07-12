package pl.szczerbal.filter;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import pl.szczerbal.ChatModifier;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

public class WordFilter {

    public enum Severity { LOW, MEDIUM, HIGH }

    public record BannedWord(String word, Severity severity) {}

    public record FilterResult(boolean blocked, List<BannedWord> found) {
        /** Returns the highest severity found, or LOW as a safe default. */
        public Severity maxSeverity() {
            return found.stream()
                    .map(BannedWord::severity)
                    .max(Comparator.naturalOrder())
                    .orElse(Severity.LOW);
        }
    }

    private final ChatModifier plugin;
    private final List<BannedWord> bannedWords = new ArrayList<>();

    public WordFilter(ChatModifier plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        bannedWords.clear();

        List<String> languages = plugin.getConfig().getStringList("word-filter.languages");
        for (String lang : languages) {
            loadLanguageFile(lang);
        }

        // Extra words defined directly in config.yml (always MEDIUM severity)
        for (String word : plugin.getConfig().getStringList("word-filter.extra")) {
            bannedWords.add(new BannedWord(word.toLowerCase(Locale.ROOT), Severity.MEDIUM));
        }

        plugin.getLogger().info("Word filter: " + bannedWords.size() + " banned words loaded.");
    }

    /** Checks a raw message and returns the filter result. */
    public FilterResult check(String message) {
        String simplified = simplify(message);
        List<BannedWord> found = new ArrayList<>();

        for (BannedWord bw : bannedWords) {
            if (simplified.contains(bw.word())) {
                found.add(bw);
            }
        }

        return new FilterResult(!found.isEmpty(), Collections.unmodifiableList(found));
    }

    private void loadLanguageFile(String lang) {
        String resourcePath = "bannedWords/" + lang + ".json";
        File file = new File(plugin.getDataFolder(), resourcePath);

        if (!file.exists()) {
            try {
                plugin.saveResource(resourcePath, false);
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Language file not found in jar: " + resourcePath);
                return;
            }
        }

        try (Reader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            JsonElement root = JsonParser.parseReader(reader);

            // Support both array format (old) and object with "words" key (new)
            JsonArray wordsArray;
            if (root.isJsonArray()) {
                wordsArray = root.getAsJsonArray();
            } else {
                wordsArray = root.getAsJsonObject().getAsJsonArray("words");
            }

            int count = 0;
            for (JsonElement elem : wordsArray) {
                JsonObject obj = elem.getAsJsonObject();
                String word = obj.get("word").getAsString().toLowerCase(Locale.ROOT);

                Severity severity;
                JsonElement severityElem = obj.get("severity");
                if (severityElem.isJsonPrimitive() && severityElem.getAsJsonPrimitive().isNumber()) {
                    // Legacy integer format: 1=HIGH, 2=MEDIUM, 3=LOW
                    int level = severityElem.getAsInt();
                    severity = switch (level) {
                        case 2 -> Severity.MEDIUM;
                        case 3 -> Severity.LOW;
                        default -> Severity.HIGH;
                    };
                } else {
                    severity = Severity.valueOf(severityElem.getAsString().toUpperCase());
                }

                bannedWords.add(new BannedWord(word, severity));
                count++;
            }

            plugin.getLogger().info("Loaded " + count + " words from bannedWords/" + lang + ".json");
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to load bannedWords/" + lang + ".json: " + e.getMessage());
        }
    }

    /**
     * Censors all found banned words in the original message.
     * Each word is replaced with its first char + "***" + its last char.
     * Case-insensitive, exact substring replacement (no punctuation-evasion handling).
     */
    public String censor(String message, FilterResult result) {
        String censored = message;
        for (BannedWord bw : result.found()) {
            String replacement = censorWord(bw.word());
            censored = censored.replaceAll("(?i)" + Pattern.quote(bw.word()), replacement);
        }
        return censored;
    }

    private String censorWord(String word) {
        if (word.length() <= 1) return "*";
        return word.charAt(0) + "***" + word.charAt(word.length() - 1);
    }

    /** Strips all non-letter/non-digit characters and lowercases the message to normalize evasion attempts. */
    private String simplify(String message) {
        return message.toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]", "");
    }
}
