package pl.szczerbal.commands;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import pl.szczerbal.ChatModifier;

import java.util.List;
import java.util.stream.Collectors;

public class MuteCommand implements CommandExecutor, TabCompleter {

    private final ChatModifier plugin;

    public MuteCommand(ChatModifier plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("chatmodifier.command.mute")) {
            sender.sendMessage(plugin.getLang("error.no-permission"));
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage(plugin.getLang("mute.usage"));
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage(plugin.getLang("mute.not-found").replace("{player}", args[0]));
            return true;
        }

        long durationMs = -1L; // -1 = permanent
        String reason = "No reason specified";

        if (args.length >= 2) {
            durationMs = parseDuration(args[1]);
            if (durationMs == Long.MIN_VALUE) {
                sender.sendMessage(plugin.getLang("mute.invalid-duration"));
                return true;
            }
        }
        if (args.length >= 3) {
            reason = String.join(" ", java.util.Arrays.copyOfRange(args, 2, args.length));
        }

        plugin.getMuteManager().muteManual(target.getUniqueId(), target.getName(), durationMs, sender.getName(), reason);

        String timeStr = durationMs == -1L
                ? plugin.getLang("mute.permanent-label")
                : plugin.getMuteManager().formatDuration(durationMs);

        if (durationMs == -1L) {
            sender.sendMessage(plugin.getLang("mute.success-permanent").replace("{player}", target.getName()));
            target.sendMessage(plugin.getLang("mute.player-notified-permanent").replace("{admin}", sender.getName()));
        } else {
            sender.sendMessage(plugin.getLang("mute.success")
                    .replace("{player}", target.getName()).replace("{time}", timeStr));
            target.sendMessage(plugin.getLang("mute.player-notified")
                    .replace("{admin}", sender.getName()).replace("{time}", timeStr));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase();
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(n -> n.toLowerCase().startsWith(prefix))
                    .collect(Collectors.toList());
        }
        if (args.length == 2) {
            return List.of("30s", "5m", "30m", "1h", "12h", "1d", "7d");
        }
        return List.of();
    }

    /** Returns milliseconds for the duration string, -1 for permanent, or Long.MIN_VALUE if invalid. */
    public static long parseDuration(String s) {
        if (s == null || s.isBlank()) return -1L;
        try {
            char suffix = s.charAt(s.length() - 1);
            long value = Long.parseLong(s.substring(0, s.length() - 1));
            return switch (Character.toLowerCase(suffix)) {
                case 's' -> value * 1_000L;
                case 'm' -> value * 60_000L;
                case 'h' -> value * 3_600_000L;
                case 'd' -> value * 86_400_000L;
                case 'w' -> value * 604_800_000L;
                default  -> Long.parseLong(s) * 1_000L; // plain number = seconds
            };
        } catch (NumberFormatException e) {
            try {
                return Long.parseLong(s) * 1_000L;
            } catch (NumberFormatException e2) {
                return Long.MIN_VALUE;
            }
        }
    }
}
