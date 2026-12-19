package com.mcmob.mobshuffle;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Tameable;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Main plugin class that periodically shuffles loaded mobs into random other mobs.
 */
public class MobShufflePlugin extends JavaPlugin {

    private boolean enabled;
    private int intervalSeconds;
    private int remainingSeconds;
    private boolean protectNamed;
    private boolean protectTamed;
    private boolean keepHealthRatio;
    private double rareBossChance;

    private final Set<EntityType> excludedFromReplace = EnumSet.noneOf(EntityType.class);
    private final Set<EntityType> excludedFromSpawn = EnumSet.noneOf(EntityType.class);
    private final Set<EntityType> rareBossMobs = EnumSet.noneOf(EntityType.class);

    private final List<EntityType> normalMobPool = new ArrayList<>();
    private final List<EntityType> rareBossPool = new ArrayList<>();

    private BukkitTask tickerTask;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadSettings();

        PluginCommand command = getCommand("mobshuffle");
        if (command != null) {
            MobShuffleCommand handler = new MobShuffleCommand(this);
            command.setExecutor(handler);
            command.setTabCompleter(handler);
        }

        startTicker();
        getLogger().info("MobShuffle enabled (interval=" + intervalSeconds
                + "s, normalPool=" + normalMobPool.size()
                + ", rareBossPool=" + rareBossPool.size() + ").");
    }

    @Override
    public void onDisable() {
        if (tickerTask != null) {
            tickerTask.cancel();
            tickerTask = null;
        }
    }

    /**
     * Reloads configuration and rebuilds spawn pools.
     */
    public void reloadSettings() {
        reloadConfig();
        FileConfiguration config = getConfig();

        this.enabled = config.getBoolean("enabled", true);
        this.intervalSeconds = Math.max(1, config.getInt("interval-seconds", 90));
        this.remainingSeconds = this.intervalSeconds;
        this.protectNamed = config.getBoolean("protect-named", true);
        this.protectTamed = config.getBoolean("protect-tamed", true);
        this.keepHealthRatio = config.getBoolean("keep-health-ratio", true);
        this.rareBossChance = Math.max(0.0, Math.min(1.0, config.getDouble("rare-boss-chance", 0.002)));

        loadEntityTypeSet(config.getStringList("excluded-from-replace"), excludedFromReplace);
        loadEntityTypeSet(config.getStringList("excluded-from-spawn"), excludedFromSpawn);
        loadEntityTypeSet(config.getStringList("rare-boss-mobs"), rareBossMobs);

        rebuildSpawnPools();
    }

    private void loadEntityTypeSet(List<String> names, Set<EntityType> target) {
        target.clear();
        for (String raw : names) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            try {
                EntityType type = EntityType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
                target.add(type);
            } catch (IllegalArgumentException ex) {
                getLogger().warning("Unknown EntityType in config.yml: " + raw);
            }
        }
    }

    private void rebuildSpawnPools() {
        normalMobPool.clear();
        rareBossPool.clear();

        for (EntityType type : EntityType.values()) {
            if (!type.isAlive() || !type.isSpawnable()) {
                continue;
            }
            Class<? extends Entity> entityClass = type.getEntityClass();
            if (entityClass == null || !Mob.class.isAssignableFrom(entityClass)) {
                continue;
            }
            if (excludedFromSpawn.contains(type)) {
                continue;
            }
            if (rareBossMobs.contains(type)) {
                rareBossPool.add(type);
            } else {
                normalMobPool.add(type);
            }
        }
    }

    private void startTicker() {
        if (tickerTask != null) {
            tickerTask.cancel();
        }
        tickerTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (!enabled) {
                return;
            }
            remainingSeconds--;
            if (remainingSeconds <= 0) {
                remainingSeconds = intervalSeconds;
                shuffleAllMobs();
            }
        }, 20L, 20L);
    }

    /**
     * Replaces every eligible mob in loaded chunks with a random other mob.
     *
     * @return number of mobs replaced
     */
    public int shuffleAllMobs() {
        if (normalMobPool.isEmpty() && rareBossPool.isEmpty()) {
            return 0;
        }

        int replacedCount = 0;
        for (World world : Bukkit.getWorlds()) {
            for (Mob mob : world.getEntitiesByClass(Mob.class)) {
                if (shouldSkipReplace(mob)) {
                    continue;
                }
                EntityType targetType = pickTargetType(mob.getType());
                if (targetType == null) {
                    continue;
                }
                if (replaceMob(world, mob, targetType)) {
                    replacedCount++;
                }
            }
        }
        return replacedCount;
    }

    private boolean shouldSkipReplace(Mob mob) {
        if (!mob.isValid() || mob.isDead()) {
            return true;
        }
        if (excludedFromReplace.contains(mob.getType())) {
            return true;
        }
        if (protectNamed && mob.customName() != null) {
            return true;
        }
        if (protectTamed && mob instanceof Tameable tameable && tameable.isTamed()) {
            return true;
        }
        return false;
    }

    private EntityType pickTargetType(EntityType currentType) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        boolean pickBoss = !rareBossPool.isEmpty()
                && (normalMobPool.isEmpty() || random.nextDouble() < rareBossChance);

        List<EntityType> pool = pickBoss ? rareBossPool : normalMobPool;
        if (pool.isEmpty()) {
            return null;
        }
        if (pool.size() == 1) {
            EntityType only = pool.get(0);
            return only == currentType ? null : only;
        }

        for (int attempt = 0; attempt < 5; attempt++) {
            EntityType candidate = pool.get(random.nextInt(pool.size()));
            if (candidate != currentType) {
                return candidate;
            }
        }
        for (EntityType candidate : pool) {
            if (candidate != currentType) {
                return candidate;
            }
        }
        return null;
    }

    private boolean replaceMob(World world, Mob oldMob, EntityType targetType) {
        Location location = oldMob.getLocation();
        double healthRatio = computeHealthRatio(oldMob);

        oldMob.remove();

        Entity spawned = world.spawnEntity(location, targetType, CreatureSpawnEvent.SpawnReason.CUSTOM);
        if (!spawned.isValid()) {
            return false;
        }

        if (keepHealthRatio && spawned instanceof LivingEntity newLiving) {
            AttributeInstance maxAttr = newLiving.getAttribute(Attribute.MAX_HEALTH);
            if (maxAttr != null) {
                double maxHealth = maxAttr.getValue();
                double targetHealth = Math.max(1.0, Math.min(maxHealth, maxHealth * healthRatio));
                newLiving.setHealth(targetHealth);
            }
        }
        return true;
    }

    private double computeHealthRatio(LivingEntity entity) {
        AttributeInstance maxAttr = entity.getAttribute(Attribute.MAX_HEALTH);
        double maxHealth = maxAttr != null ? maxAttr.getValue() : 20.0;
        if (maxHealth <= 0.0) {
            return 1.0;
        }
        return Math.max(0.0, Math.min(1.0, entity.getHealth() / maxHealth));
    }

    public boolean isShuffleEnabled() {
        return enabled;
    }

    public void setShuffleEnabled(boolean enabled) {
        this.enabled = enabled;
        if (enabled && remainingSeconds <= 0) {
            remainingSeconds = intervalSeconds;
        }
    }

    public int getIntervalSeconds() {
        return intervalSeconds;
    }

    public void setIntervalSeconds(int seconds) {
        this.intervalSeconds = Math.max(1, seconds);
        this.remainingSeconds = this.intervalSeconds;
        getConfig().set("interval-seconds", this.intervalSeconds);
        saveConfig();
    }

    public int getRemainingSeconds() {
        return remainingSeconds;
    }

    public void resetTimer() {
        this.remainingSeconds = this.intervalSeconds;
    }
}
