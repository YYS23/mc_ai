package com.mcitemboom.itembomb;

import org.bukkit.Location;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * 掉落物炸弹：任何掉落物生成后等待 delay-ticks（默认 56 tick / 2.8 秒），
 * 在原位置产生一次威力 6.0 的爆炸（等同充能苦力怕）。
 */
public final class ItemBombPlugin extends JavaPlugin implements Listener {

    private long delayTicks;
    private float power;
    private boolean breakBlocks;
    private boolean setFire;
    private int maxExplosionsPerTick;
    private boolean chainReaction;

    private int explosionsThisTick;
    private boolean exploding;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadSettings();

        getServer().getPluginManager().registerEvents(this, this);
        // 每 tick 重置一次限流计数
        getServer().getScheduler().runTaskTimer(this, () -> explosionsThisTick = 0, 0L, 1L);

        getLogger().info("ItemBomb enabled: delay=" + delayTicks + " ticks, power=" + power
                + ", break-blocks=" + breakBlocks + ", set-fire=" + setFire);
    }

    private void reloadSettings() {
        delayTicks = Math.max(1L, getConfig().getLong("delay-ticks", 56L));
        power = (float) getConfig().getDouble("power", 6.0);
        breakBlocks = getConfig().getBoolean("break-blocks", true);
        setFire = getConfig().getBoolean("set-fire", true);
        maxExplosionsPerTick = getConfig().getInt("max-explosions-per-tick", 8);
        chainReaction = getConfig().getBoolean("chain-reaction", false);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onItemSpawn(ItemSpawnEvent event) {
        // 默认不把爆炸产生的方块/怪物掉落再变成炸弹，避免连锁炸图
        if (exploding && !chainReaction) {
            return;
        }
        arm(event.getEntity(), delayTicks);
    }

    private void arm(Item item, long delay) {
        item.getScheduler().runDelayed(this, task -> tryExplode(item), null, delay);
    }

    private void tryExplode(Item item) {
        if (!item.isValid()) {
            return; // 已被拾取、合并或移除
        }
        if (maxExplosionsPerTick > 0 && explosionsThisTick >= maxExplosionsPerTick) {
            arm(item, 1L); // 本 tick 配额用完，排到下一 tick
            return;
        }
        explosionsThisTick++;

        Location loc = item.getLocation();
        item.remove(); // 掉落物对爆炸免疫，先移除，避免炸完物品还躺在地上
        exploding = true;
        try {
            loc.getWorld().createExplosion(loc, power, setFire, breakBlocks);
        } finally {
            exploding = false;
        }
    }
}
