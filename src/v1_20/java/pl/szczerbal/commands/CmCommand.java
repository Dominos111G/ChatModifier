package pl.szczerbal.commands;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import pl.szczerbal.ChatModifier;
import pl.szczerbal.managers.HistoryManager;
import pl.szczerbal.managers.HistoryManager.HistoryType;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * /cm (and /chatmodifier) — meta-command that exposes mute, unmute, and history
 * as subcommands. Useful when another plugin shadows /mute or /unmute.
 *
 * Usage:
 *   /cm mute   <player> [duration] [reason]
 *   /cm unmute <player>
 *   /cm history <player> <all|disallowed|mutes>
 */
public class CmCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = List.of("mute", "unmute", "history");
    private static final List<String> HISTORY_TYPES = List.of("all", "disallowed", "mutes");

    private final ChatModifier plugin;
    private final MuteCommand muteCmd;
    private final UnmuteCommand unmuteCmd;

    public CmCommand(ChatModifier plugin, MuteCommand muteCmd, UnmuteCommand unmuteCmd) {
        this.plugin     = plugin;
        this.muteCmd    = muteCmd;
        this.unmuteCmd  = unmuteCmd;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            sender.sendMessage(plugin.getLang("cm.usage"));
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        String[] rest = java.util.Arrays.copyOfRange(args, 1, args.length);

        return switch (sub) {
            case "mute"    -> muteCmd.onCommand(sender, command, label, rest);
            case "unmute"  -> unmuteCmd.onCommand(sender, command, label, rest);
            case "history" -> handleHistory(sender, rest);
            default        -> {
                sender.sendMessage(plugin.getLang("cm.usage"));
                yield true;
            }
        };
    }

    private boolean handleHistory(CommandSender sender, String[] args) {
        if (!sender.hasPermission("chatmodifier.command.history")) {
            sender.sendMessage(plugin.getLang("error.no-permission"));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(plugin.getLang("history.usage"));
            return true;
        }

        String playerName = args[0];
        HistoryType type;
        try {
            type = HistoryType.valueOf(args[1].toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            sender.sendMessage(plugin.getLang("history.usage"));
            return true;
        }

        List<String> entries = plugin.getHistoryManager().getHistory(playerName, type);

        sender.sendMessage(plugin.getLang("history.header")
                .replace("{player}", playerName)
                .replace("{type}", args[1].toLowerCase()));

        if (entries.isEmpty()) {
            sender.sendMessage(plugin.getLang("history.no-entries"));
        } else {
            for (String entry : entries) {
                String color = switch (type) {
                    case MUTES      -> "§4";
                    case DISALLOWED -> "§c";
                    case ALL        -> entry.contains("[BLOCKED:") ? "§c"
                                     : entry.contains("] MUTE ") ? "§4" : "§7";
                };
                sender.sendMessage(color + entry);
            }
        }

        sender.sendMessage(plugin.getLang("history.footer")
                .replace("{count}", String.valueOf(entries.size())));
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase();
            return SUBCOMMANDS.stream().filter(s -> s.startsWith(prefix)).collect(Collectors.toList());
        }

        if (args.length >= 2) {
            return switch (args[0].toLowerCase(Locale.ROOT)) {
                case "mute"    -> muteCmd.onTabComplete(sender, command, label,
                                        java.util.Arrays.copyOfRange(args, 1, args.length));
                case "unmute"  -> unmuteCmd.onTabComplete(sender, command, label,
                                        java.util.Arrays.copyOfRange(args, 1, args.length));
                case "history" -> handleHistoryTab(args);
                default        -> List.of();
            };
        }
        return List.of();
    }

    private List<String> handleHistoryTab(String[] args) {
        // args[0]="history", args[1]=player, args[2]=type
        if (args.length == 2) {
            String prefix = args[1].toLowerCase();
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(n -> n.toLowerCase().startsWith(prefix))
                    .collect(Collectors.toList());
        }
        if (args.length == 3) {
            String prefix = args[2].toLowerCase();
            return HISTORY_TYPES.stream().filter(t -> t.startsWith(prefix)).collect(Collectors.toList());
        }
        return List.of();
    }
}
