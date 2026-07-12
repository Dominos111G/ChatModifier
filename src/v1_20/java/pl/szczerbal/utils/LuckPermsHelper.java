package pl.szczerbal.utils;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.cacheddata.CachedMetaData;
import net.luckperms.api.model.user.User;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public class LuckPermsHelper {
    private static LuckPerms luckPerms;

    public static void initialize() {
        if (Bukkit.getPluginManager().getPlugin("LuckPerms") == null) {
            Bukkit.getLogger().warning("[CM] LuckPerms not found!");
            return;
        }

        try {
            luckPerms = LuckPermsProvider.get();
            Bukkit.getLogger().info("[CM] LuckPerms API loaded successfully!");
        } catch (Exception e) {
            Bukkit.getLogger().warning("[CM] Failed to load LuckPerms API: " + e.getMessage());
        }
    }

    public static String getPlayerPrefix(Player player) {
        if (luckPerms == null) return "";

        try {
            User user = luckPerms.getUserManager().getUser(player.getUniqueId());
            if (user == null) return "";

            CachedMetaData metaData = user.getCachedData().getMetaData();
            String prefix = metaData.getPrefix();

            return prefix != null ? ChatColorsUtils.formatColors(prefix) : "";
        } catch (Exception e) {
            return "";
        }
    }

    public static String getPlayerSuffix(Player player) {
        if (luckPerms == null) return "";

        try {
            User user = luckPerms.getUserManager().getUser(player.getUniqueId());
            if (user == null) return "";

            CachedMetaData metaData = user.getCachedData().getMetaData();
            String suffix = metaData.getSuffix();

            return suffix != null ? ChatColorsUtils.formatColors(suffix) : "";
        } catch (Exception e) {
            return "";
        }
    }

    public static boolean isAvailable() {
        return luckPerms != null;
    }
}
