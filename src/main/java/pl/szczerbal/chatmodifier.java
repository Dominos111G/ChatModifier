package pl.szczerbal;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import pl.szczerbal.commands.CmCommand;
import pl.szczerbal.commands.GlobalCommand;
import pl.szczerbal.commands.MsgCommand;
import pl.szczerbal.commands.MuteCommand;
import pl.szczerbal.commands.ReplyCommand;
import pl.szczerbal.commands.ShoutCommand;
import pl.szczerbal.commands.SpyCommand;
import pl.szczerbal.commands.UnmuteCommand;
import pl.szczerbal.filter.WordFilter;
import pl.szczerbal.listeners.ChatListener;
import pl.szczerbal.listeners.RequirementListener;
import pl.szczerbal.logging.ChatLogger;
import pl.szczerbal.managers.HistoryManager;
import pl.szczerbal.managers.MessageManager;
import pl.szczerbal.managers.MuteManager;
import pl.szczerbal.managers.RequirementsManager;
import pl.szczerbal.managers.SpyManager;
import pl.szczerbal.utils.EmptyTabCompleter;
import pl.szczerbal.utils.LuckPermsHelper;

import java.io.File;
import java.lang.reflect.Constructor;
import java.util.List;

import org.bstats.bukkit.Metrics;

public class ChatModifier extends JavaPlugin {
    private MessageManager messageManager;
    private SpyManager spyManager;
    private WordFilter wordFilter;
    private ChatLogger chatLogger;
    private MuteManager muteManager;
    private HistoryManager historyManager;
    private RequirementsManager requirementsManager;
    private FileConfiguration langConfig;

    @Override
    public void onEnable() {
        // ============================================================
        // bStats Configuration
        int pluginId = 35942;
        Metrics metrics = new Metrics(this, pluginId);
        // ============================================================

        String version = resolveMinecraftVersion();
        getLogger().info("Detected Minecraft server version: " + version);

        if (isSupported(version)) {
            enable(version);
        } else {
            getLogger().severe("Minecraft " + version + " is not supported. Required: 1.20.1–1.20.6 or 1.21.x");
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    @Override
    public void onDisable() {
        if (spyManager != null) spyManager.clearAll();
        if (requirementsManager != null) requirementsManager.save();
    }

    // -------------------------------------------------------------------------
    // Accessors

    public MessageManager getMessageManager()               { return messageManager; }
    public SpyManager getSpyManager()                       { return spyManager; }
    public WordFilter getWordFilter()                       { return wordFilter; }
    public ChatLogger getChatLogger()                       { return chatLogger; }
    public MuteManager getMuteManager()                     { return muteManager; }
    public HistoryManager getHistoryManager()               { return historyManager; }
    public RequirementsManager getRequirementsManager()     { return requirementsManager; }

    /** Returns a lang.yml message by dot-separated key, with & color codes translated. */
    public String getLang(String key) {
        String value = langConfig.getString(key);
        if (value == null) {
            getLogger().warning("Missing lang key: " + key);
            return "§cMissing lang key: " + key;
        }
        return ChatColor.translateAlternateColorCodes('&', value);
    }

    // -------------------------------------------------------------------------
    // Startup

    private boolean isSupported(String version) {
        // Accepts any 1.20.x or 1.21.x (including future sub-versions)
        return version.startsWith("1.20.") || version.startsWith("1.21.")
                || version.equals("1.20") || version.equals("1.21");
    }

    private void enable(String version) {
        try {
            LuckPermsHelper.initialize();
            saveDefaultConfig();
            loadLang();

            wordFilter          = new WordFilter(this);
            chatLogger          = new ChatLogger(this);
            muteManager         = new MuteManager(this);
            historyManager      = new HistoryManager(this);
            requirementsManager = new RequirementsManager(this);
            messageManager      = new MessageManager(this);
            spyManager          = new SpyManager();

            registerCommands();
            getServer().getPluginManager().registerEvents(new ChatListener(this), this);
            getServer().getPluginManager().registerEvents(new RequirementListener(this), this);

            if (LuckPermsHelper.isAvailable()) {
                getLogger().info("LuckPerms integration enabled.");
            } else {
                getLogger().warning("LuckPerms not found. Prefix support is disabled.");
            }

            getLogger().info("ChatModifier enabled on Minecraft " + version + ".");
        } catch (Exception exception) {
            getLogger().severe("Failed to enable ChatModifier: " + exception.getMessage());
            exception.printStackTrace();
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    // -------------------------------------------------------------------------
    // Command registration

    private void registerCommands() {
        ShoutCommand   shoutCmd   = new ShoutCommand(this);
        GlobalCommand  globalCmd  = new GlobalCommand(this);
        MsgCommand     msgCmd     = new MsgCommand(this);
        ReplyCommand   replyCmd   = new ReplyCommand(this);
        SpyCommand     spyCmd     = new SpyCommand(this);
        MuteCommand    muteCmd    = new MuteCommand(this);
        UnmuteCommand  unmuteCmd  = new UnmuteCommand(this);
        CmCommand      cmCmd      = new CmCommand(this, muteCmd, unmuteCmd);

        registerCommand("shout",        shoutCmd,  null);
        registerCommand("global",       globalCmd, null);
        registerCommand("msg",          msgCmd,    msgCmd);
        registerCommand("reply",        replyCmd,  null);
        registerCommand("spy",          spyCmd,    null);
        registerCommand("mute",         muteCmd,   muteCmd);
        registerCommand("unmute",       unmuteCmd, unmuteCmd);
        registerCommand("cm",           cmCmd,     cmCmd);
        registerCommand("chatmodifier", cmCmd,     cmCmd);

        registerExtraAliases("shout",  shoutCmd,  null);
        registerExtraAliases("global", globalCmd, null);
        registerExtraAliases("msg",    msgCmd,    msgCmd);
        registerExtraAliases("reply",  replyCmd,  null);
        registerExtraAliases("spy",    spyCmd,    null);
    }

    private void registerCommand(String name, CommandExecutor executor, TabCompleter tabCompleter) {
        PluginCommand command = getCommand(name);
        if (command == null) {
            getLogger().warning("Command /" + name + " is missing in plugin.yml");
            return;
        }
        command.setExecutor(executor);
        command.setTabCompleter(tabCompleter != null ? tabCompleter : new EmptyTabCompleter());
    }

    /**
     * Registers additional aliases from config.yml (commands.<name>.extra-aliases)
     * by injecting them into the server's CommandMap at startup.
     * Requires a server restart to take effect (not /reload).
     */
    private void registerExtraAliases(String commandName, CommandExecutor executor, TabCompleter tabCompleter) {
        List<String> aliases = getConfig().getStringList("commands." + commandName + ".extra-aliases");
        if (aliases.isEmpty()) return;

        try {
            Constructor<PluginCommand> ctor = PluginCommand.class.getDeclaredConstructor(String.class, Plugin.class);
            ctor.setAccessible(true);

            for (String alias : aliases) {
                PluginCommand cmd = ctor.newInstance(alias, this);
                cmd.setExecutor(executor);
                cmd.setTabCompleter(tabCompleter != null ? tabCompleter : new EmptyTabCompleter());
                getServer().getCommandMap().register(getName().toLowerCase(), cmd);
                getLogger().info("Registered extra alias /" + alias + " → /" + commandName);
            }
        } catch (Exception e) {
            getLogger().warning("Failed to register extra aliases for " + commandName + ": " + e.getMessage());
        }
    }

    // -------------------------------------------------------------------------
    // Lang

    private void loadLang() {
        File langFile = new File(getDataFolder(), "lang.yml");
        if (!langFile.exists()) {
            saveResource("lang.yml", false);
        }
        langConfig = YamlConfiguration.loadConfiguration(langFile);

        // Keys missing from the server's lang.yml fall back to the bundled default.
        java.io.InputStream defaultStream = getResource("lang.yml");
        if (defaultStream != null) {
            YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                    new java.io.InputStreamReader(defaultStream, java.nio.charset.StandardCharsets.UTF_8));
            langConfig.setDefaults(defaults);
        }
    }

    // -------------------------------------------------------------------------
    // Utilities

    private String resolveMinecraftVersion() {
        String v = Bukkit.getMinecraftVersion();
        if (v != null && !v.isBlank()) return v.trim();

        String bv = Bukkit.getBukkitVersion();
        if (bv == null || bv.isBlank()) return "unknown";
        return bv.split("-")[0].trim();
    }
}
