package com.mceat.eatrandomenchant;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemConsumeEvent;

public final class EatEnchantListener implements Listener {

    private final EatRandomEnchantPlugin plugin;

    public EatEnchantListener(EatRandomEnchantPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerConsume(PlayerItemConsumeEvent event) {
        if (!plugin.isPluginEnabled()) {
            return;
        }

        Player player = event.getPlayer();
        if (!player.hasPermission("eatrandomenchant.use")) {
            return;
        }

        if (plugin.isOnlyEdible() && !event.getItem().getType().isEdible()) {
            return;
        }

        // Run 1 tick later so vanilla consumption finishes updating the hand stack first.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                plugin.applyRandomEnchantment(player);
            }
        });
    }
}
