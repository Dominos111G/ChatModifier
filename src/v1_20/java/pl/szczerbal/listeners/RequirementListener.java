package pl.szczerbal.listeners;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import pl.szczerbal.ChatModifier;

import java.util.List;

public class RequirementListener implements Listener {

    private final ChatModifier plugin;

    public RequirementListener(ChatModifier plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        List<String> unlocked = plugin.getRequirementsManager()
                .recordBreak(event.getPlayer().getUniqueId(), event.getBlock().getType());

        for (String feature : unlocked) {
            event.getPlayer().sendMessage(
                    plugin.getLang("requirements.unlocked-" + feature));
        }
    }
}
