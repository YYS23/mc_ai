package com.carvs.mcmobspeed;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

/**
 * 给所有非玩家生物附加无限时长的速度效果。
 * amplifier = 1 表示速度 II（0 = 速度 I，2 = 速度 III）。
 */
public final class McMobSpeedPlugin extends JavaPlugin implements Listener {

    private boolean enabled = true;
    private int amplifier = 1;
    private boolean hideParticles = true;
    private int refreshIntervalTicks = 100;

    private BukkitTask refreshTask;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadSettings();
        getServer().getPluginManager().registerEvents(this, this);

        if (!enabled) {
            getLogger().info("已加载，但配置为禁用（enabled: false）。");
            return;
        }

        int count = refreshAll();
        getLogger().info("已启用：非玩家生物速度等级 = " + (amplifier + 1)
                + "（amplifier=" + amplifier + "），启动时补加 " + count + " 个生物。");

        if (refreshIntervalTicks > 0) {
            refreshTask = Bukkit.getScheduler().runTaskTimer(
                    this, () -> refreshAll(), refreshIntervalTicks, refreshIntervalTicks);
        }
    }

    @Override
    public void onDisable() {
        if (refreshTask != null) {
            refreshTask.cancel();
            refreshTask = null;
        }
        getLogger().info("已关闭。");
    }

    private void loadSettings() {
        enabled = getConfig().getBoolean("enabled", true);
        amplifier = clamp(getConfig().getInt("amplifier", 1), 0, 255);
        hideParticles = getConfig().getBoolean("hide-particles", true);
        refreshIntervalTicks = Math.max(0, getConfig().getInt("refresh-interval-ticks", 100));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        if (!enabled) {
            return;
        }
        // 生成事件触发时实体还没真正加入世界，isValid() 可能是 false；
        // 推迟到下一 tick 再加，保证属性/NBT 已经初始化完成。
        LivingEntity spawned = event.getEntity();
        Bukkit.getScheduler().runTask(this, () -> applyIfNeeded(spawned));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        if (!enabled) {
            return;
        }
        for (Entity entity : event.getEntities()) {
            if (entity instanceof LivingEntity living) {
                applyIfNeeded(living);
            }
        }
    }

    /** 遍历所有已加载世界补齐效果，返回本次实际补加的生物数量。 */
    private int refreshAll() {
        if (!enabled) {
            return 0;
        }
        int applied = 0;
        for (World world : Bukkit.getWorlds()) {
            for (LivingEntity entity : world.getLivingEntities()) {
                if (applyIfNeeded(entity)) {
                    applied++;
                }
            }
        }
        return applied;
    }

    private boolean applyIfNeeded(LivingEntity entity) {
        if (entity instanceof Player || !entity.isValid()) {
            return false;
        }

        PotionEffect current = entity.getPotionEffect(PotionEffectType.SPEED);
        if (current != null
                && current.getAmplifier() == amplifier
                && current.isInfinite()) {
            return false;
        }

        entity.addPotionEffect(new PotionEffect(
                PotionEffectType.SPEED,
                PotionEffect.INFINITE_DURATION,
                amplifier,
                false,
                !hideParticles,
                true
        ), true);
        return true;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
