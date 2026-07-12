package pl.szczerbal.commands;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.metadata.MetadataValue;
import pl.szczerbal.ChatModifier;
import pl.szczerbal.managers.MessageManager;

import java.util.ArrayList;
import java.util.List;

public class MsgCommand implements CommandExecutor, TabCompleter {
    private final ChatModifier plugin;

    public MsgCommand(ChatModifier plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player playerSender)) {
            sender.sendMessage(plugin.getLang("error.players-only"));
            return true;
        }

        if (args.length < 2) {
            playerSender.sendMessage(plugin.getLang("msg.usage"));
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);

        if (target == null) {
            playerSender.sendMessage(plugin.getLang("msg.offline").replace("{name}", args[0]));
            return true;
        }

        if (target.equals(playerSender)) {
            playerSender.sendMessage(plugin.getLang("msg.self"));
            return true;
        }

        // Determine whether the target is hidden (vanish or spectator)
        boolean isTargetHidden = target.getGameMode() == GameMode.SPECTATOR;
        if (!isTargetHidden) {
            for (MetadataValue meta : target.getMetadata("vanished")) {
                if (meta.asBoolean()) {
                    isTargetHidden = true;
                    break;
                }
            }
        }

        // Collect the full message from remaining args
        StringBuilder messageBuilder = new StringBuilder();
        for (int i = 1; i < args.length; i++) {
            if (i > 1) messageBuilder.append(" ");
            messageBuilder.append(args[i]);
        }

        playerMsg(playerSender, target, messageBuilder.toString(), isTargetHidden);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();

        // Only complete the first argument (player name)
        if (args.length == 1) {
            String partialName = args[0].toLowerCase();

            for (Player player : Bukkit.getOnlinePlayers()) {
                // Skip self
                if (sender instanceof Player && player.equals((Player) sender)) {
                    continue;
                }

                // Skip hidden players if sender lacks the see-hidden permission
                if (isPlayerHidden(player) && !sender.hasPermission("chatmodifier.seehidden")) {
                    continue;
                }

                if (player.getName().toLowerCase().startsWith(partialName)) {
                    completions.add(player.getName());
                }
            }
        }

        return completions;
    }

    private boolean isPlayerHidden(Player player) {
        if (player.getGameMode() == GameMode.SPECTATOR) {
            return true;
        }

        for (MetadataValue meta : player.getMetadata("vanished")) {
            if (meta.asBoolean()) {
                return true;
            }
        }

        return false;
    }

    private void playerMsg(Player sender, Player target, String message, boolean isTargetHidden) {
        Bukkit.getLogger().info("MSG " + sender.getName() + " -> " + target.getName() + ": " + message);

        plugin.getMessageManager().sendPrivateMessage(
                sender,
                target,
                message,
                "",
                MessageManager.MessageType.MSG,
                isTargetHidden
        );
    }
}
