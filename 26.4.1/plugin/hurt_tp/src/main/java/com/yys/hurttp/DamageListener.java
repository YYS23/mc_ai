package com.yys.hurttp;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

public class DamageListener implements Listener {
    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final TeleportService teleportService;

    public DamageListener(JavaPlugin plugin, ConfigManager config, TeleportService teleportService) {
        this.plugin = plugin;
        this.config = config;
        this.teleportService = teleportService;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        if (config.isIgnoreZeroDamage() && event.getFinalDamage() <= 0.0) {
            return;
        }

        final String causeName = event.getCause().name();
        // Schedule 1 tick later so lethal damage resolves (real death skips TP; Totem pop still TPs).
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!plugin.isEnabled() || !player.isOnline() || player.isDead()) {
                return;
            }
            if (player.getGameMode() == GameMode.SPECTATOR) {
                return;
            }
            teleportService.triggerRandomTeleport(player, causeName);
        }, 1L);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        teleportService.cleanupPlayer(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        teleportService.cleanupPlayer(event.getEntity().getUniqueId());
    }
}
