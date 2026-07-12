package pl.szczerbal.commands;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.metadata.MetadataValue;
import pl.szczerbal.ChatModifier;
import pl.szczerbal.managers.MessageManager;

import java.util.UUID;

public class ReplyCommand implements CommandExecutor {
    private final ChatModifier plugin;

    public ReplyCommand(ChatModifier plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player playerSender)) {
            sender.sendMessage(plugin.getLang("error.players-only"));
            return true;
        }

        if (args.length < 1) {
            playerSender.sendMessage(plugin.getLang("reply.usage"));
            return true;
        }

        // Look up the last conversation partner
        UUID lastMessaged = plugin.getMessageManager().getLastMessaged(playerSender.getUniqueId());

        if (lastMessaged == null) {
            playerSender.sendMessage(plugin.getLang("reply.no-conversation"));
            playerSender.sendMessage(plugin.getLang("reply.no-conversation-hint"));
            return true;
        }

        Player target = Bukkit.getPlayer(lastMessaged);

        if (target == null) {
            playerSender.sendMessage(plugin.getLang("msg.recipient-offline"));
            return true;
        }

        // Treat spectator and vanished players as offline
        if (target.getGameMode() == GameMode.SPECTATOR) {
            playerSender.sendMessage(plugin.getLang("msg.recipient-offline"));
            return true;
        }

        for (MetadataValue meta : target.getMetadata("vanished")) {
            if (meta.asBoolean()) {
                playerSender.sendMessage(plugin.getLang("msg.recipient-offline"));
                return true;
            }
        }

        // Collect the full message from args
        StringBuilder messageBuilder = new StringBuilder();
        for (int i = 0; i < args.length; i++) {
            if (i > 0) messageBuilder.append(" ");
            messageBuilder.append(args[i]);
        }

        plugin.getMessageManager().sendPrivateMessage(
                playerSender,
                target,
                messageBuilder.toString(),
                "",
                MessageManager.MessageType.MSG
        );

        return true;
    }
}
