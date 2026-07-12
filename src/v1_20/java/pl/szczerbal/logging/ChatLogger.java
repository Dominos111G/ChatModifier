package pl.szczerbal.logging;

import pl.szczerbal.ChatModifier;
import pl.szczerbal.filter.WordFilter;
import pl.szczerbal.managers.MessageManager.MessageType;

import java.io.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.List;

public class ChatLogger {

    private final ChatModifier plugin;
    private final File logsDir;

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    public ChatLogger(ChatModifier plugin) {
        this.plugin = plugin;
        this.logsDir = new File(plugin.getDataFolder(), "logs");
        this.logsDir.mkdirs();
    }

    /**
     * Logs a local / global / shout chat message.
     * For SHOUT and GLOBAL the viewers list should contain ["ALL"].
     */
    public void logChat(MessageType type, String sender, String message,
                        Collection<String> viewers, WordFilter.FilterResult result) {
        log(type.name(), sender, null, message, viewers, result);
    }

    /**
     * Logs an auto-mute or manual mute event.
     * @param durationMs mute duration in ms, or -1 for permanent
     */
    public void logMute(String playerName, long durationMs, String reason) {
        if (!plugin.getConfig().getBoolean("logging.enabled", true)) return;
        String time = LocalTime.now().format(TIME_FMT);
        String duration = durationMs == -1L ? "permanent" : formatMs(durationMs);
        String line = "[" + time + "] MUTE " + playerName
                + " - Duration: " + duration
                + " - Reason: " + reason;
        append(line);
    }

    private String formatMs(long ms) {
        long hours   = ms / 3_600_000L;
        long minutes = (ms % 3_600_000L) / 60_000L;
        long seconds = (ms % 60_000L) / 1_000L;
        if (hours > 0) return hours + "h " + minutes + "m";
        if (minutes > 0) return minutes + "m " + seconds + "s";
        return seconds + "s";
    }

    /**
     * Logs a private message (/msg, /reply).
     * Viewers are sender + recipient when delivered, or empty when blocked.
     */
    public void logPrivate(String sender, String recipient, String message,
                           WordFilter.FilterResult result) {
        List<String> viewers = result.blocked()
                ? List.of()
                : List.of(sender, recipient);
        log("MSG", sender, recipient, message, viewers, result);
    }

    // -------------------------------------------------------------------------

    private void log(String type, String sender, String recipient,
                     String message, Collection<String> viewers,
                     WordFilter.FilterResult result) {

        if (!plugin.getConfig().getBoolean("logging.enabled", true)) return;
        if (!result.blocked() && !plugin.getConfig().getBoolean("logging.log-clean", true)) return;

        String time = LocalTime.now().format(TIME_FMT);
        StringBuilder line = new StringBuilder();

        line.append("[").append(time).append("] ");
        line.append(type).append(" ");
        line.append(sender);

        if (recipient != null) {
            line.append(" -> ").append(recipient);
        }

        line.append(": ").append(message);

        if (result.blocked()) {
            line.append(" [BLOCKED:").append(result.maxSeverity()).append("]");
        }

        line.append(" - Viewers: ");
        if (viewers == null || viewers.isEmpty()) {
            line.append("NONE");
        } else {
            line.append(String.join(", ", viewers));
        }

        append(line.toString());
    }

    private synchronized void append(String line) {
        String date = LocalDate.now().format(DATE_FMT);
        File logFile = new File(logsDir, "word-" + date + ".log");

        try (FileWriter fw = new FileWriter(logFile, true);
             BufferedWriter bw = new BufferedWriter(fw)) {
            bw.write(line);
            bw.newLine();
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to write to log file: " + e.getMessage());
        }
    }
}
