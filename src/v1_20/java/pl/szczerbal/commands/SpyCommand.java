package pl.szczerbal.commands;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import pl.szczerbal.ChatModifier;

public class SpyCommand implements CommandExecutor {
    private final ChatModifier plugin;

    public SpyCommand(ChatModifier plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.getLang("error.players-only"));
            return true;
        }

        if (!player.hasPermission("chatmodifier.spy")) {
            player.sendMessage(plugin.getLang("error.no-permission"));
            return true;
        }

        if (args.length == 0) {
            // Display current spy status
            boolean chatSpy = plugin.getSpyManager().isChatSpyEnabled(player.getUniqueId());
            boolean msgSpy = plugin.getSpyManager().isMsgSpyEnabled(player.getUniqueId());

            player.sendMessage(plugin.getLang("spy.header"));
            player.sendMessage(plugin.getLang("spy.chat-label") + " " + plugin.getLang(chatSpy ? "spy.on" : "spy.off"));
            player.sendMessage(plugin.getLang("spy.msg-label") + " " + plugin.getLang(msgSpy ? "spy.on" : "spy.off"));
            player.sendMessage(plugin.getLang("spy.footer"));
            player.sendMessage(plugin.getLang("spy.usage"));
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "chat" -> {
                boolean enabled = plugin.getSpyManager().toggleChatSpy(player.getUniqueId());
                player.sendMessage(plugin.getLang(enabled ? "spy.chat-enabled" : "spy.chat-disabled"));
                if (enabled) {
                    player.sendMessage(plugin.getLang("spy.chat-enabled-info"));
                }
            }
            case "msg" -> {
                boolean enabled = plugin.getSpyManager().toggleMsgSpy(player.getUniqueId());
                player.sendMessage(plugin.getLang(enabled ? "spy.msg-enabled" : "spy.msg-disabled"));
                if (enabled) {
                    player.sendMessage(plugin.getLang("spy.msg-enabled-info"));
                }
            }
            default -> player.sendMessage(plugin.getLang("spy.invalid-arg"));
        }

        return true;
    }
}
