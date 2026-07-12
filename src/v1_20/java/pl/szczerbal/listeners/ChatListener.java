package pl.szczerbal.listeners;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.metadata.MetadataValue;
import pl.szczerbal.ChatModifier;
import pl.szczerbal.managers.MessageManager;

import java.util.*;

public class ChatListener implements Listener {
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final ChatModifier plugin;

    public ChatListener(ChatModifier plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        int distance = plugin.getConfig().getInt("chat.distance", 50);

        // Remove expired cooldown entries
        long currentTime = System.currentTimeMillis();
        cooldowns.entrySet().removeIf(entry -> (currentTime - entry.getValue()) > 30000);

        Player sender = event.getPlayer();
        event.setCancelled(true);

        Collection<Player> players = new ArrayList<>();

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.getWorld().getName().equals(sender.getWorld().getName())) continue;
            if (player.getGameMode() == GameMode.SPECTATOR) continue;

            boolean isVanished = player.getMetadata("vanished").stream().anyMatch(MetadataValue::asBoolean);
            if (isVanished) continue;

            // distance <= 0 means infinite range (whole world)
            if (distance > 0 && player.getLocation().distance(sender.getLocation()) > distance) continue;

            players.add(player);
        }

        if (!trySendMessage(sender)) return;

        plugin.getMessageManager().sendMessage(sender, players, event.getMessage(), "", MessageManager.MessageType.CHAT);
    }

    private boolean trySendMessage(Player player) {
        long cooldownTime = getCooldownTime(player);
        if (cooldownTime == 0) return true;

        UUID playerId = player.getUniqueId();
        long currentTime = System.currentTimeMillis();

        if (cooldowns.containsKey(playerId)) {
            long timeLeft = (cooldowns.get(playerId) + cooldownTime) - currentTime;

            if (timeLeft > 0) {
                player.sendMessage(plugin.getLang("chat.cooldown"));
                return false;
            }
        }

        cooldowns.put(playerId, currentTime);
        return true;
    }

    private long getCooldownTime(Player player) {
        if (!plugin.getConfig().contains("chat.cooldown")) {
            plugin.getConfig().set("chat.cooldown", 3000);
            plugin.saveConfig();
        }

        if (player.hasPermission("chatmodifier.cooldown.bypass")) {
            return 0;
        }
        return plugin.getConfig().getLong("chat.cooldown", 3000);
    }
}
