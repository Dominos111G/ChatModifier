package pl.szczerbal.managers;

import pl.szczerbal.ChatModifier;

import java.io.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class HistoryManager {

    public enum HistoryType { ALL, DISALLOWED, MUTES }

    private static final int MAX_RESULTS = 20;

    private final ChatModifier plugin;

    public HistoryManager(ChatModifier plugin) {
        this.plugin = plugin;
    }

    /**
     * Returns up to MAX_RESULTS log lines relevant to the given player and type.
     * Each entry is a formatted string ready to be sent as a chat message.
     */
    public List<String> getHistory(String playerName, HistoryType type) {
        File logsDir = new File(plugin.getDataFolder(), "logs");
        if (!logsDir.exists()) return List.of();

        File[] files = logsDir.listFiles((dir, name) -> name.startsWith("word-") && name.endsWith(".log"));
        if (files == null || files.length == 0) return List.of();

        // Sort files by filename (which encodes the date) oldest → newest
        java.util.Arrays.sort(files, Comparator.comparing(File::getName));

        List<String> results = new ArrayList<>();

        for (File file : files) {
            String date = extractDate(file.getName());
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    new FileInputStream(file), java.nio.charset.StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (matchesFilter(line, playerName, type)) {
                        results.add(date + " " + line);
                    }
                }
            } catch (IOException e) {
                plugin.getLogger().warning("Failed to read log file " + file.getName() + ": " + e.getMessage());
            }
        }

        // Return only the last MAX_RESULTS entries
        int from = Math.max(0, results.size() - MAX_RESULTS);
        return results.subList(from, results.size());
    }

    // -------------------------------------------------------------------------

    private boolean matchesFilter(String line, String playerName, HistoryType type) {
        return switch (type) {
            case MUTES       -> isMuteLine(line, playerName);
            case DISALLOWED  -> isBlockedLine(line, playerName);
            case ALL         -> involvesSender(line, playerName) || isMuteLine(line, playerName);
        };
    }

    /** MUTE lines: "[HH:mm:ss] MUTE PlayerName - ..." */
    private boolean isMuteLine(String line, String playerName) {
        if (!line.contains("] MUTE ")) return false;
        int typeEnd = line.indexOf("] MUTE ") + "] MUTE ".length();
        String rest = line.substring(typeEnd);
        return rest.toLowerCase().startsWith(playerName.toLowerCase() + " ");
    }

    /** Lines containing [BLOCKED:...] where the player is the sender. */
    private boolean isBlockedLine(String line, String playerName) {
        return line.contains("[BLOCKED:") && involvesSender(line, playerName);
    }

    /**
     * Checks whether playerName appears as sender in a log line.
     * Format: "[HH:mm:ss] TYPE sender: ..." or "[HH:mm:ss] TYPE sender -> ..."
     */
    private boolean involvesSender(String line, String playerName) {
        // Find the position after "] TYPE "
        int bracket = line.indexOf(']');
        if (bracket < 0 || bracket + 2 >= line.length()) return false;
        String rest = line.substring(bracket + 2); // skip "] "
        // rest = "TYPE sender: ..." or "MUTE sender - ..."
        int space = rest.indexOf(' ');
        if (space < 0) return false;
        String afterType = rest.substring(space + 1); // "sender: ..." or "sender -> ..."

        // Extract sender: up to first ':' or ' ->' or ' -'
        int colonIdx  = afterType.indexOf(':');
        int arrowIdx  = afterType.indexOf(" ->");
        int dashIdx   = afterType.indexOf(" -");
        int end = afterType.length();
        if (colonIdx  >= 0) end = Math.min(end, colonIdx);
        if (arrowIdx  >= 0) end = Math.min(end, arrowIdx);
        // dashIdx only as fallback (MUTE lines already handled)
        if (dashIdx   >= 0) end = Math.min(end, dashIdx);

        String sender = afterType.substring(0, end);
        return sender.equalsIgnoreCase(playerName);
    }

    private String extractDate(String filename) {
        // filename: "word-YYYY-MM-DD.log" → "YYYY-MM-DD"
        if (filename.startsWith("word-") && filename.endsWith(".log")) {
            return filename.substring("word-".length(), filename.length() - ".log".length());
        }
        return "?";
    }
}
