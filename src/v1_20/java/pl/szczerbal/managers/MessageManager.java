package pl.szczerbal.managers;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.command.CommandSender;
import pl.szczerbal.ChatModifier;
import pl.szczerbal.filter.WordFilter;
import pl.szczerbal.filter.WordFilter.Severity;
import pl.szczerbal.utils.LuckPermsHelper;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class MessageManager {

    public enum MessageType {
        CHAT,   // Local chat
        GLOBAL, // Global message (/global)
        SHOUT,  // Shout broadcast (/shout)
        MSG     // Private message (/msg)
    }

    // Matches http://, https://, www. prefixes and common TLDs without a protocol prefix
    private static final Pattern LINK_PATTERN = Pattern.compile(
        "(?i)(?:https?://|www\\.)[^\\s]+" +
        "|(?:[a-z0-9](?:[a-z0-9\\-]{0,61}[a-z0-9])?\\.)" +
        "(?:com|net|org|pl|de|ru|xyz|gg|io|me|info|co|uk|eu|tv|cc|app|dev|live|mc|games?)" +
        "(?:/[^\\s]*)?"
    );

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
        "[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,}"
    );

    private final ChatModifier plugin;
    private final Map<UUID, UUID> lastMessaged = new HashMap<>();
    // Anti-repeat: last N messages per player (lowercased)
    private final Map<UUID, Deque<String>> messageHistory = new HashMap<>();

    public MessageManager(ChatModifier plugin) {
        this.plugin = plugin;
    }

    // -------------------------------------------------------------------------
    // Public API

    public void sendMessage(CommandSender sender, Collection<? extends Player> recipients,
                            String message, String prefix, MessageType messageType) {

        // 1. Mute check
        if (sender instanceof Player player && plugin.getMuteManager().isMuted(player.getUniqueId())) {
            long remaining = plugin.getMuteManager().getMuteRemainingMs(player.getUniqueId());
            player.sendMessage(plugin.getLang("mute.blocked").replace("{time}", formatDuration(remaining)));
            return;
        }

        // 2. Chat requirement check (only for CHAT type — shout is checked in ShoutCommand)
        if (messageType == MessageType.CHAT && sender instanceof Player player) {
            if (!plugin.getRequirementsManager().meetsRequirement(player.getUniqueId(), "chat")) {
                player.sendMessage(plugin.getLang("requirements.chat-locked")
                        .replace("{amount}", String.valueOf(plugin.getRequirementsManager().getRequiredAmount("chat")))
                        .replace("{block}", plugin.getRequirementsManager().getRequiredBlockName("chat"))
                        .replace("{progress}", plugin.getRequirementsManager().progressInfo(player.getUniqueId(), "chat")));
                return;
            }
        }

        // 3. Anti-repeat check (only players)
        if (sender instanceof Player player && isRepeat(player, message)) {
            player.sendMessage(plugin.getLang("chat.repeat"));
            return;
        }

        // 4. Allowed-chars check
        String blockedChars = checkChars(message);
        if (!blockedChars.isEmpty()) {
            sender.sendMessage(plugin.getLang("chat.message-not-sent"));
            sender.sendMessage(plugin.getLang("chat.blocked-chars") + blockedChars);
            return;
        }

        // 5. Link check
        if (plugin.getConfig().getBoolean("chat.block-links", true)
                && LINK_PATTERN.matcher(message).find()) {
            sender.sendMessage(plugin.getLang("chat.link-blocked"));
            return;
        }

        // 6. Email check
        if (plugin.getConfig().getBoolean("chat.block-emails", true)
                && EMAIL_PATTERN.matcher(message).find()) {
            sender.sendMessage(plugin.getLang("chat.email-blocked"));
            return;
        }

        // 7. Word filter
        WordFilter.FilterResult filterResult = plugin.getWordFilter().check(message);
        if (filterResult.blocked()) {
            boolean hardBlock = plugin.getConfig().getBoolean("word-filter.hard-block", true);
            if (hardBlock) {
                sender.sendMessage(plugin.getLang("chat.inappropriate"));
                sender.sendMessage(plugin.getLang("chat.inappropriate-msg").replace("{message}", message));
                plugin.getChatLogger().logChat(messageType, sender.getName(), message, List.of(), filterResult);
                applyViolation(sender, filterResult.maxSeverity());
                return;
            }
            message = plugin.getWordFilter().censor(message, filterResult);
            sender.sendMessage(plugin.getLang("chat.censored"));
            applyViolation(sender, filterResult.maxSeverity());
        }

        // 8. Send message
        String formattedMessage = formatMessage(sender, message, prefix);
        int distance = plugin.getConfig().getInt("chat.distance", 50);
        Set<Player> allRecipients = new HashSet<>(recipients);
        Set<Player> spyers = new HashSet<>();

        if (!messageType.equals(MessageType.GLOBAL)) {
            for (UUID spyId : plugin.getSpyManager().getChatSpies()) {
                Player spy = Bukkit.getPlayer(spyId);
                if (spy != null && !allRecipients.contains(spy)) spyers.add(spy);
            }
        }

        if (allRecipients.size() <= 1) {
            sender.sendMessage(formattedMessage);
            sender.sendMessage(plugin.getLang("chat.no-recipients").replace("{distance}", String.valueOf(distance)));
            plugin.getChatLogger().logChat(messageType, sender.getName(), message,
                    List.of(sender.getName()), filterResult);
            return;
        }

        for (Player recipient : recipients) {
            recipient.sendMessage(formattedMessage);
            if (messageType.equals(MessageType.GLOBAL)) {
                recipient.playSound(recipient.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.5f, 1.0f);
            }
        }
        for (Player spy : spyers) {
            spy.sendMessage(ChatColor.GRAY + "[SPY] " + formattedMessage);
        }

        boolean isBroadcast = messageType == MessageType.SHOUT || messageType == MessageType.GLOBAL;
        List<String> viewerNames = isBroadcast
                ? List.of("ALL")
                : recipients.stream().map(Player::getName).collect(Collectors.toList());
        plugin.getChatLogger().logChat(messageType, sender.getName(), message, viewerNames, filterResult);
    }

    public void sendPrivateMessage(CommandSender sender, Player recipient,
                                   String message, String prefix, MessageType messageType) {
        sendPrivateMessage(sender, recipient, message, prefix, messageType, false);
    }

    public void sendPrivateMessage(CommandSender sender, Player recipient,
                                   String message, String prefix, MessageType messageType,
                                   boolean isRecipientHidden) {
        // 1. Mute check
        if (sender instanceof Player player && plugin.getMuteManager().isMuted(player.getUniqueId())) {
            long remaining = plugin.getMuteManager().getMuteRemainingMs(player.getUniqueId());
            player.sendMessage(plugin.getLang("mute.blocked").replace("{time}", formatDuration(remaining)));
            return;
        }

        // 2. Allowed-chars check
        String blockedChars = checkChars(message);
        if (!blockedChars.isEmpty()) {
            sender.sendMessage(plugin.getLang("chat.message-not-sent"));
            sender.sendMessage(plugin.getLang("chat.blocked-chars") + blockedChars);
            return;
        }

        // 3. Link check
        if (plugin.getConfig().getBoolean("chat.block-links", true)
                && LINK_PATTERN.matcher(message).find()) {
            sender.sendMessage(plugin.getLang("chat.link-blocked"));
            return;
        }

        // 4. Email check
        if (plugin.getConfig().getBoolean("chat.block-emails", true)
                && EMAIL_PATTERN.matcher(message).find()) {
            sender.sendMessage(plugin.getLang("chat.email-blocked"));
            return;
        }

        // 5. Word filter
        WordFilter.FilterResult filterResult = plugin.getWordFilter().check(message);
        if (filterResult.blocked()) {
            boolean hardBlock = plugin.getConfig().getBoolean("word-filter.hard-block", true);
            if (hardBlock) {
                sender.sendMessage(plugin.getLang("chat.inappropriate"));
                sender.sendMessage(plugin.getLang("chat.inappropriate-msg").replace("{message}", message));
                plugin.getChatLogger().logPrivate(sender.getName(), recipient.getName(), message, filterResult);
                applyViolation(sender, filterResult.maxSeverity());
                return;
            }
            message = plugin.getWordFilter().censor(message, filterResult);
            sender.sendMessage(plugin.getLang("chat.censored"));
            applyViolation(sender, filterResult.maxSeverity());
        }

        // 6. Send
        String recipientMessage    = formatPrivateMessage((Player) sender, recipient, message, false);
        String senderConfirmation  = formatPrivateMessage((Player) sender, recipient, message, true);
        String spyMessage          = formatPrivateMessageSpy((Player) sender, recipient, message);

        if (isRecipientHidden) {
            recipient.sendMessage(ChatColor.GRAY + "" + ChatColor.ITALIC + recipientMessage);
            sender.sendMessage(senderConfirmation);
            sender.sendMessage(plugin.getLang("msg.recipient-hidden"));
        } else {
            recipient.sendMessage(recipientMessage);
            recipient.playSound(recipient.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.0f);
            sender.sendMessage(senderConfirmation);
        }

        for (UUID spyId : plugin.getSpyManager().getMsgSpies()) {
            Player spy = Bukkit.getPlayer(spyId);
            if (spy != null && !spy.equals(sender) && !spy.equals(recipient)) {
                spy.sendMessage(ChatColor.GRAY + "[SPY] " + spyMessage);
            }
        }

        lastMessaged.put(((Player) sender).getUniqueId(), recipient.getUniqueId());
        lastMessaged.put(recipient.getUniqueId(), ((Player) sender).getUniqueId());
        plugin.getChatLogger().logPrivate(sender.getName(), recipient.getName(), message, filterResult);
    }

    public UUID getLastMessaged(UUID playerId) {
        return lastMessaged.get(playerId);
    }

    public void broadcastMessage(CommandSender sender, String message, String prefix, MessageType messageType) {
        sendMessage(sender, Bukkit.getOnlinePlayers(), message, prefix, messageType);
    }

    // -------------------------------------------------------------------------
    // Anti-repeat

    /**
     * Returns true if the message was already sent within the last N messages.
     * Also adds the message to history (regardless of result).
     */
    private boolean isRepeat(Player player, String message) {
        if (!plugin.getConfig().getBoolean("chat.anti-repeat.enabled", true)) return false;
        int historySize = Math.max(1, Math.min(5,
                plugin.getConfig().getInt("chat.anti-repeat.history", 3)));

        Deque<String> history = messageHistory.computeIfAbsent(
                player.getUniqueId(), k -> new ArrayDeque<>());

        String normalized = message.toLowerCase(Locale.ROOT);
        boolean repeated = history.contains(normalized);

        history.addLast(normalized);
        while (history.size() > historySize) history.removeFirst();

        return repeated;
    }

    // -------------------------------------------------------------------------
    // Formatting

    private String formatMessage(CommandSender sender, String message, String prefix) {
        String playerPrefix = LuckPermsHelper.getPlayerPrefix((Player) sender);
        StringBuilder formatted = new StringBuilder();
        if (!prefix.isEmpty()) formatted.append(prefix).append(" ");
        if (!playerPrefix.isEmpty()) formatted.append(playerPrefix).append(" ");
        formatted.append(ChatColor.GRAY).append(sender.getName())
                .append(": ").append(ChatColor.WHITE).append(message);
        return formatted.toString();
    }

    private String formatPrivateMessage(Player sender, Player recipient, String message, boolean isSenderView) {
        String senderPrefix    = LuckPermsHelper.getPlayerPrefix(sender);
        String recipientPrefix = LuckPermsHelper.getPlayerPrefix(recipient);
        String you = plugin.getLang("chat.you");
        StringBuilder formatted = new StringBuilder();
        formatted.append(ChatColor.GRAY).append(ChatColor.ITALIC);
        if (isSenderView) {
            formatted.append(you).append(ChatColor.GRAY).append(ChatColor.ITALIC).append(" → ");
            if (!recipientPrefix.isEmpty()) formatted.append(recipientPrefix).append(" ");
            formatted.append(recipient.getName());
        } else {
            if (!senderPrefix.isEmpty()) formatted.append(senderPrefix).append(" ");
            formatted.append(sender.getName()).append(ChatColor.GRAY).append(ChatColor.ITALIC).append(" → ");
            formatted.append(you);
        }
        formatted.append(ChatColor.GRAY).append(ChatColor.ITALIC)
                .append(": ").append(ChatColor.WHITE).append(message);
        return formatted.toString();
    }

    private String formatPrivateMessageSpy(Player sender, Player recipient, String message) {
        String senderPrefix    = LuckPermsHelper.getPlayerPrefix(sender);
        String recipientPrefix = LuckPermsHelper.getPlayerPrefix(recipient);
        StringBuilder formatted = new StringBuilder();
        formatted.append(ChatColor.GRAY).append(ChatColor.ITALIC);
        if (!senderPrefix.isEmpty()) formatted.append(senderPrefix).append(" ");
        formatted.append(sender.getName()).append(ChatColor.GRAY).append(ChatColor.ITALIC).append(" → ");
        if (!recipientPrefix.isEmpty()) formatted.append(recipientPrefix).append(" ");
        formatted.append(recipient.getName());
        formatted.append(ChatColor.GRAY).append(ChatColor.ITALIC)
                .append(": ").append(ChatColor.WHITE).append(message);
        return formatted.toString();
    }

    // -------------------------------------------------------------------------
    // Auto-mute helpers

    private void applyViolation(CommandSender sender, Severity severity) {
        if (!(sender instanceof Player player)) return;
        boolean wasMuted = plugin.getMuteManager().recordViolation(player.getUniqueId(), player.getName(), severity);
        if (wasMuted) {
            long remaining = plugin.getMuteManager().getMuteRemainingMs(player.getUniqueId());
            player.sendMessage(plugin.getLang("mute.auto-muted").replace("{time}", formatDuration(remaining)));
        }
    }

    private String formatDuration(long ms) {
        return plugin.getMuteManager().formatDuration(ms);
    }

    // -------------------------------------------------------------------------
    // Character filter

    /** Returns a comma-separated string of blocked characters, or empty string if all chars are allowed. */
    public String checkChars(String text) {
        String allowedPattern = plugin.getConfig().getString("chat.allowed-chars");
        if (allowedPattern == null) return "";
        if (text.matches(allowedPattern)) return "";
        StringJoiner invalidChars = new StringJoiner(", ");
        for (String c : text.split("")) {
            if (!c.matches(allowedPattern)) invalidChars.add(c);
        }
        return invalidChars.toString();
    }
}
