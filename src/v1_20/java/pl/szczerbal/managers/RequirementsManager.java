package pl.szczerbal.managers;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import pl.szczerbal.ChatModifier;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class RequirementsManager {

    private final ChatModifier plugin;
    private final File dataFile;

    // UUID → material → count broken
    private final Map<UUID, EnumMap<Material, Integer>> progress = new HashMap<>();

    public static final List<String> FEATURES = List.of("chat", "shout");

    public RequirementsManager(ChatModifier plugin) {
        this.plugin = plugin;
        this.dataFile = new File(plugin.getDataFolder(), "data/block-progress.yml");
        load();
    }

    // -------------------------------------------------------------------------
    // Requirement checks

    /**
     * Returns true if the player meets the requirement for the given feature,
     * or if the requirement is disabled.
     */
    public boolean meetsRequirement(UUID playerId, String feature) {
        if (!plugin.getConfig().getBoolean("requirements." + feature + ".enabled", false)) return true;

        Material mat = getRequiredMaterial(feature);
        if (mat == null) return true;

        int required = plugin.getConfig().getInt("requirements." + feature + ".amount", 10);
        return getCount(playerId, mat) >= required;
    }

    /**
     * Returns a "current/required BLOCK_NAME" progress string for the lang key.
     */
    public String progressInfo(UUID playerId, String feature) {
        Material mat = getRequiredMaterial(feature);
        int required = plugin.getConfig().getInt("requirements." + feature + ".amount", 10);
        int current = mat != null ? getCount(playerId, mat) : 0;
        String blockName = mat != null ? formatName(mat) : "?";
        return current + "/" + required + " " + blockName;
    }

    public int getRequiredAmount(String feature) {
        return plugin.getConfig().getInt("requirements." + feature + ".amount", 10);
    }

    public String getRequiredBlockName(String feature) {
        Material mat = getRequiredMaterial(feature);
        return mat != null ? formatName(mat) : "?";
    }

    public int getCount(UUID playerId, Material material) {
        return progress.getOrDefault(playerId, new EnumMap<>(Material.class))
                       .getOrDefault(material, 0);
    }

    // -------------------------------------------------------------------------
    // Progress tracking

    /**
     * Records one block broken. Returns the list of features whose requirement
     * was just fulfilled (i.e. player crossed the threshold with this break).
     */
    public List<String> recordBreak(UUID playerId, Material material) {
        EnumMap<Material, Integer> map = progress.computeIfAbsent(playerId, k -> new EnumMap<>(Material.class));
        int prev = map.getOrDefault(material, 0);
        int next = prev + 1;
        map.put(material, next);

        List<String> unlocked = new ArrayList<>();
        for (String feature : FEATURES) {
            if (!plugin.getConfig().getBoolean("requirements." + feature + ".enabled", false)) continue;
            Material req = getRequiredMaterial(feature);
            if (req != material) continue;
            int required = plugin.getConfig().getInt("requirements." + feature + ".amount", 10);
            if (prev < required && next >= required) {
                unlocked.add(feature);
            }
        }
        return unlocked;
    }

    // -------------------------------------------------------------------------
    // Persistence

    public void save() {
        dataFile.getParentFile().mkdirs();
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, EnumMap<Material, Integer>> entry : progress.entrySet()) {
            String uuid = entry.getKey().toString();
            for (Map.Entry<Material, Integer> matEntry : entry.getValue().entrySet()) {
                if (matEntry.getValue() > 0) {
                    yaml.set(uuid + "." + matEntry.getKey().name(), matEntry.getValue());
                }
            }
        }
        try {
            yaml.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to save block-progress.yml: " + e.getMessage());
        }
    }

    private void load() {
        if (!dataFile.exists()) return;
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(dataFile);
        for (String uuidStr : yaml.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(uuidStr);
                ConfigurationSection section = yaml.getConfigurationSection(uuidStr);
                if (section == null) continue;
                EnumMap<Material, Integer> map = new EnumMap<>(Material.class);
                for (String matName : section.getKeys(false)) {
                    try {
                        map.put(Material.valueOf(matName), section.getInt(matName));
                    } catch (IllegalArgumentException ignored) {}
                }
                if (!map.isEmpty()) progress.put(uuid, map);
            } catch (IllegalArgumentException ignored) {}
        }
        plugin.getLogger().info("Loaded block-progress for " + progress.size() + " players.");
    }

    // -------------------------------------------------------------------------

    private Material getRequiredMaterial(String feature) {
        String name = plugin.getConfig().getString("requirements." + feature + ".block", "DIRT");
        try {
            return Material.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Invalid material in requirements." + feature + ".block: " + name);
            return null;
        }
    }

    private String formatName(Material mat) {
        // "DARK_OAK_LOG" → "Dark Oak Log"
        String[] parts = mat.name().split("_");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0)));
            sb.append(part.substring(1).toLowerCase(Locale.ROOT));
        }
        return sb.toString();
    }
}
