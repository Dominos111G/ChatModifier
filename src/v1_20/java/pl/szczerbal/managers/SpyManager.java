package pl.szczerbal.managers;

import org.bukkit.entity.Player;
import java.util.*;

public class SpyManager {
    private final Set<UUID> chatSpyEnabled = new HashSet<>();
    private final Set<UUID> msgSpyEnabled = new HashSet<>();

    public boolean toggleChatSpy(UUID playerId) {
        if (chatSpyEnabled.contains(playerId)) {
            chatSpyEnabled.remove(playerId);
            return false;
        } else {
            chatSpyEnabled.add(playerId);
            return true;
        }
    }

    public boolean toggleMsgSpy(UUID playerId) {
        if (msgSpyEnabled.contains(playerId)) {
            msgSpyEnabled.remove(playerId);
            return false;
        } else {
            msgSpyEnabled.add(playerId);
            return true;
        }
    }

    public boolean isChatSpyEnabled(UUID playerId) {
        return chatSpyEnabled.contains(playerId);
    }

    public boolean isMsgSpyEnabled(UUID playerId) {
        return msgSpyEnabled.contains(playerId);
    }

    public Set<UUID> getChatSpies() {
        return new HashSet<>(chatSpyEnabled);
    }

    public Set<UUID> getMsgSpies() {
        return new HashSet<>(msgSpyEnabled);
    }

    public void removePlayer(UUID playerId) {
        chatSpyEnabled.remove(playerId);
        msgSpyEnabled.remove(playerId);
    }

    public void clearAll() {
        chatSpyEnabled.clear();
        msgSpyEnabled.clear();
    }
}