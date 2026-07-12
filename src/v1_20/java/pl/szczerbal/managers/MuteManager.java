package pl.szczerbal.managers;

import pl.szczerbal.ChatModifier;
import pl.szczerbal.filter.WordFilter.Severity;

import java.util.*;

public class MuteManager {

    /** Sentinel: mute expiry stored as -1L means permanent. */
    private static final long PERMANENT = -1L;

    private final ChatModifier plugin;

    // player UUID → severity → list of violation timestamps (ms)
    private final Map<UUID, EnumMap<Severity, List<Long>>> violations = new HashMap<>();
    // player UUID → mute expiry (ms epoch), or PERMANENT
    private final Map<UUID, Long> muteExpiry = new HashMap<>();

    public MuteManager(ChatModifier plugin) {
        this.plugin = plugin;
    }

    // -------------------------------------------------------------------------
    // Query

    public boolean isMuted(UUID playerId) {
        Long expiry = muteExpiry.get(playerId);
        if (expiry == null) return false;
        if (expiry == PERMANENT) return true;
        if (System.currentTimeMillis() >= expiry) {
            muteExpiry.remove(playerId);
            return false;
        }
        return true;
    }

    /**
     * Returns remaining mute time in milliseconds.
     * Returns -1 if permanently muted, 0 if not muted.
     */
    public long getMuteRemainingMs(UUID playerId) {
        Long expiry = muteExpiry.get(playerId);
        if (expiry == null) return 0;
        if (expiry == PERMANENT) return PERMANENT;
        return Math.max(0, expiry - System.currentTimeMillis());
    }

    // -------------------------------------------------------------------------
    // Manual mute / unmute (called from /mute command)

    /**
     * Mutes a player manually.
     * @param durationMs duration in milliseconds, or -1 for permanent
     */
    public void muteManual(UUID playerId, String playerName, long durationMs, String admin, String reason) {
        if (durationMs == PERMANENT) {
            muteExpiry.put(playerId, PERMANENT);
        } else {
            muteExpiry.put(playerId, System.currentTimeMillis() + durationMs);
        }
        plugin.getChatLogger().logMute(playerName, durationMs, "MANUAL (" + admin + "): " + reason);
    }

    /** Returns true if the player was actually muted before unmuting. */
    public boolean unmute(UUID playerId) {
        violations.remove(playerId);
        return muteExpiry.remove(playerId) != null;
    }

    // -------------------------------------------------------------------------
    // Auto-mute from word filter (called from MessageManager)

    /** Auto-mute used internally — duration from config, reason includes severity. */
    private void mute(UUID playerId, String playerName, long durationMs, Severity severity) {
        muteExpiry.put(playerId, System.currentTimeMillis() + durationMs);
        plugin.getChatLogger().logMute(playerName, durationMs, "AUTO (" + severity.name() + ")");
    }

    /**
     * Records one violation at the given severity for this player.
     * Prunes old timestamps, then checks whether the threshold is reached.
     *
     * @return true if the player was auto-muted as a result of this violation
     */
    public boolean recordViolation(UUID playerId, String playerName, Severity severity) {
        if (!plugin.getConfig().getBoolean("auto-mute.enabled", true)) return false;

        String key             = severity.name().toLowerCase();
        long   windowMs        = plugin.getConfig().getLong("auto-mute." + key + ".window",   defaultWindow(severity));
        int    countThreshold  = plugin.getConfig().getInt ("auto-mute." + key + ".count",    defaultCount(severity));
        long   muteDurationMs  = plugin.getConfig().getLong("auto-mute." + key + ".duration", defaultDuration(severity));

        List<Long> timestamps = violations
                .computeIfAbsent(playerId, k -> new EnumMap<>(Severity.class))
                .computeIfAbsent(severity, k -> new ArrayList<>());

        long now = System.currentTimeMillis();
        timestamps.removeIf(ts -> (now - ts) > windowMs);
        timestamps.add(now);

        if (timestamps.size() >= countThreshold) {
            mute(playerId, playerName, muteDurationMs, severity);
            timestamps.clear();
            return true;
        }
        return false;
    }

    // -------------------------------------------------------------------------
    // Duration formatting (public so commands can reuse it)

    public String formatDuration(long ms) {
        if (ms == PERMANENT) return plugin.getLang("mute.permanent-label");
        long hours   = ms / 3_600_000L;
        long minutes = (ms % 3_600_000L) / 60_000L;
        long seconds = (ms % 60_000L) / 1_000L;
        if (hours > 0) return hours + "h " + minutes + "m";
        if (minutes > 0) return minutes + "m " + seconds + "s";
        return seconds + "s";
    }

    // -------------------------------------------------------------------------
    // Defaults

    private long defaultWindow(Severity severity) {
        return switch (severity) {
            case LOW    -> 25 * 60_000L;
            case MEDIUM -> 45 * 60_000L;
            case HIGH   ->  5 * 60_000L;
        };
    }

    private int defaultCount(Severity severity) {
        return switch (severity) {
            case LOW, MEDIUM -> 3;
            case HIGH        -> 1;
        };
    }

    private long defaultDuration(Severity severity) {
        return switch (severity) {
            case LOW    -> 30 * 60_000L;
            case MEDIUM, HIGH -> 60 * 60_000L;
        };
    }
}
