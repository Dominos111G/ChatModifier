package pl.szczerbal.commands;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import pl.szczerbal.ChatModifier;
import pl.szczerbal.managers.MessageManager.MessageType;

public class ShoutCommand implements CommandExecutor {
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final ChatModifier plugin;

    public ShoutCommand(ChatModifier plugin) {
        this.plugin = plugin;
    }

    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            sender.sendMessage(plugin.getLang("shout.usage"));
            return true;
        }

        if (!plugin.getConfig().getBoolean("shout.enabled", true)) {
            sender.sendMessage(plugin.getLang("shout.disabled"));
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.getLang("error.players-only"));
            return true;
        }

        if (!plugin.getRequirementsManager().meetsRequirement(player.getUniqueId(), "shout")) {
            player.sendMessage(plugin.getLang("requirements.shout-locked")
                    .replace("{amount}", String.valueOf(plugin.getRequirementsManager().getRequiredAmount("shout")))
                    .replace("{block}", plugin.getRequirementsManager().getRequiredBlockName("shout"))
                    .replace("{progress}", plugin.getRequirementsManager().progressInfo(player.getUniqueId(), "shout")));
            return true;
        }

        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();
        long cooldownTime = plugin.getConfig().getLong("shout.cooldown", 900000L);

        if (cooldowns.containsKey(uuid)) {
            long remaining = cooldownTime - (now - cooldowns.get(uuid));
            if (remaining > 0L) {
                long minutes = remaining / 60000L;
                long seconds = remaining % 60000L / 1000L;
                player.sendMessage(plugin.getLang("shout.cooldown")
                        .replace("{minutes}", String.valueOf(minutes))
                        .replace("{seconds}", String.valueOf(seconds)));
                return true;
            }
        }

        String message = String.join(" ", args);
        String prefix = ChatColor.RED + "[KRZYK]";

        plugin.getMessageManager().broadcastMessage(sender, message, prefix, MessageType.SHOUT);

        cooldowns.put(uuid, now);
        return true;
    }

    public boolean isEnabled() {
        return plugin.getConfig().getBoolean("shout.enabled", true);
    }

    public void setEnabled(boolean enabled) {
        plugin.getConfig().set("shout.enabled", enabled);
        plugin.saveConfig();
    }

    public void setCooldownTime(long cooldownMs) {
        plugin.getConfig().set("shout.cooldown", cooldownMs);
        plugin.saveConfig();
    }

    public long getCooldownTime() {
        return plugin.getConfig().getLong("shout.cooldown", 900000L);
    }
}
