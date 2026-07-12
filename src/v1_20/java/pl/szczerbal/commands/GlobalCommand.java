package pl.szczerbal.commands;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import pl.szczerbal.ChatModifier;
import pl.szczerbal.managers.MessageManager.MessageType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class GlobalCommand implements CommandExecutor {
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final ChatModifier plugin;

    public GlobalCommand(ChatModifier plugin) {
        this.plugin = plugin;
    }

    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("chatmodifier.command.global")) {
            sender.sendMessage(plugin.getLang("error.no-permission"));
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage(plugin.getLang("global.usage"));
            return true;
        }

        if (!plugin.getConfig().getBoolean("global.enabled", true)) {
            sender.sendMessage(plugin.getLang("global.disabled"));
            return true;
        }

        if (!(sender instanceof Player)) {
            sender.sendMessage(plugin.getLang("error.players-only"));
            return true;
        }

        String message = String.join(" ", args);
        String prefix = ChatColor.DARK_AQUA + "[GLOBAL]";

        plugin.getMessageManager().broadcastMessage(sender, message, prefix, MessageType.GLOBAL);
        return true;
    }

    public boolean isEnabled() {
        return plugin.getConfig().getBoolean("global.enabled", true);
    }

    public void setEnabled(boolean enabled) {
        plugin.getConfig().set("global.enabled", enabled);
        plugin.saveConfig();
    }
}
