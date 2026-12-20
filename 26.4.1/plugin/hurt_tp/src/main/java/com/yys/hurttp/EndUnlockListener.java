package com.yys.hurttp;

import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;

public class EndUnlockListener implements Listener {
    private final EndUnlockManager endUnlockManager;

    public EndUnlockListener(EndUnlockManager endUnlockManager) {
        this.endUnlockManager = endUnlockManager;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerChangedWorld(PlayerChangedWorldEvent event) {
        checkPlayer(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        checkPlayer(event.getPlayer());
    }

    private void checkPlayer(Player player) {
        if (player.getWorld().getEnvironment() == World.Environment.THE_END) {
            endUnlockManager.unlock(player.getName(), true);
        }
    }
}
