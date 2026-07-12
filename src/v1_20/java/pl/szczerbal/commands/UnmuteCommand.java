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

public class UnmuteCommand implements CommandExecutor, TabCompleter {

    private final ChatModifier plugin;

    public UnmuteCommand(ChatModifier plugin) {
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
            sender.sendMessage(plugin.getLang("mute.unmute-usage"));
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage(plugin.getLang("mute.not-found").replace("{player}", args[0]));
            return true;
        }

        boolean wasMuted = plugin.getMuteManager().unmute(target.getUniqueId());
        if (!wasMuted) {
            sender.sendMessage(plugin.getLang("mute.not-muted").replace("{player}", target.getName()));
        } else {
            sender.sendMessage(plugin.getLang("mute.unmute-success").replace("{player}", target.getName()));
            target.sendMessage(plugin.getLang("mute.player-unmuted").replace("{admin}", sender.getName()));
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
        return List.of();
    }
}
