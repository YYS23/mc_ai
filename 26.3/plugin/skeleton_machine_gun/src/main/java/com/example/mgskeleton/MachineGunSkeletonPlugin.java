package com.example.mgskeleton;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.AbstractSkeleton;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Boss;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class MachineGunSkeletonPlugin extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {

    private static final Set<String> BOSS_TYPE_NAMES = Set.of(
            "ENDER_DRAGON", "WITHER", "WARDEN", "ELDER_GUARDIAN"
    );

    private final Random random = new Random();
    private BukkitTask fireTask;

    private boolean enabled;
    private long fireIntervalTicks;
    private double range;
    private double arrowSpeed;
    private double spread;
    private double arrowBaseDamage;
    private boolean playSound;

    private boolean conversionEnabled;
    private boolean conversionOnlyHostile;
    private double conversionDefaultChance;
    private double conversionEndChance;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadSettings();
        getServer().getPluginManager().registerEvents(this, this);

        var cmd = getCommand("mgskeleton");
        if (cmd != null) {
            cmd.setExecutor(this);
            cmd.setTabCompleter(this);
        }

        startFireTask();
        getLogger().info("MachineGunSkeleton enabled! Interval=" + fireIntervalTicks + " ticks ("
                + String.format("%.1f", 20.0 / fireIntervalTicks) + " shots/sec)");
    }

    @Override
    public void onDisable() {
        stopFireTask();
    }

    private void loadSettings() {
        reloadConfig();
        var cfg = getConfig();
        enabled = cfg.getBoolean("enabled", true);
        fireIntervalTicks = Math.max(1L, cfg.getLong("fire-interval-ticks", 2L));
        range = Math.max(1.0, cfg.getDouble("range", 24.0));
        arrowSpeed = Math.max(0.2, cfg.getDouble("arrow-speed", 2.0));
        spread = Math.max(0.0, cfg.getDouble("spread", 0.06));
        arrowBaseDamage = Math.max(0.1, cfg.getDouble("arrow-base-damage", 2.0));
        playSound = cfg.getBoolean("play-sound", true);

        conversionEnabled = cfg.getBoolean("spawn-conversion.enabled", true);
        conversionOnlyHostile = cfg.getBoolean("spawn-conversion.only-hostile-mobs", true);
        conversionDefaultChance = clampChance(cfg.getDouble("spawn-conversion.default-chance", 0.10));
        conversionEndChance = clampChance(cfg.getDouble("spawn-conversion.end-chance", 0.30));
    }

    private double clampChance(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    private void startFireTask() {
        stopFireTask();
        fireTask = Bukkit.getScheduler().runTaskTimer(this, this::tickArrowMobs, fireIntervalTicks, fireIntervalTicks);
    }

    private void stopFireTask() {
        if (fireTask != null) {
            fireTask.cancel();
            fireTask = null;
        }
    }

    private void tickArrowMobs() {
        if (!enabled) {
            return;
        }
        double rangeSq = range * range;

        for (World world : Bukkit.getWorlds()) {
            for (Mob mob : world.getEntitiesByClass(Mob.class)) {
                if (!isArrowShooter(mob)) {
                    continue;
                }
                LivingEntity target = mob.getTarget();
                if (!isValidTarget(mob, target, rangeSq)) {
                    continue;
                }
                shootAtTarget(mob, target);
            }
        }
    }

    private boolean isArrowShooter(Mob mob) {
        if (!mob.isValid() || mob.isDead()) {
            return false;
        }
        EntityEquipment eq = mob.getEquipment();
        if (eq == null) {
            return false;
        }
        Material main = eq.getItemInMainHand().getType();
        Material off = eq.getItemInOffHand().getType();
        return isArrowWeapon(main) || isArrowWeapon(off);
    }

    private boolean isArrowWeapon(Material mat) {
        return mat == Material.BOW || mat == Material.CROSSBOW;
    }

    private boolean isHoldingCrossbow(Mob mob) {
        EntityEquipment eq = mob.getEquipment();
        if (eq == null) {
            return false;
        }
        return eq.getItemInMainHand().getType() == Material.CROSSBOW
                || eq.getItemInOffHand().getType() == Material.CROSSBOW;
    }

    private boolean isValidTarget(Mob shooter, LivingEntity target, double rangeSq) {
        if (target == null || !target.isValid() || target.isDead()) {
            return false;
        }
        if (target instanceof Player player) {
            GameMode mode = player.getGameMode();
            if (mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR) {
                return false;
            }
        }
        if (!target.getWorld().equals(shooter.getWorld())) {
            return false;
        }
        if (shooter.getLocation().distanceSquared(target.getLocation()) > rangeSq) {
            return false;
        }
        return shooter.hasLineOfSight(target);
    }

    private void shootAtTarget(Mob shooter, LivingEntity target) {
        Location eye = shooter.getEyeLocation();
        Location targetPos = target.getEyeLocation().clone().add(0.0, -0.25, 0.0);

        Vector dir = targetPos.toVector().subtract(eye.toVector());
        double distance = dir.length();
        if (distance < 0.01) {
            return;
        }

        // Slight gravity compensation based on distance
        dir.setY(dir.getY() + distance * 0.045);
        dir.normalize();

        if (spread > 0.0) {
            dir.add(new Vector(
                    (random.nextDouble() - 0.5) * 2.0 * spread,
                    (random.nextDouble() - 0.5) * 2.0 * spread,
                    (random.nextDouble() - 0.5) * 2.0 * spread
            ));
            dir.normalize();
        }

        Vector velocity = dir.multiply(arrowSpeed);
        Arrow arrow = shooter.launchProjectile(Arrow.class, velocity);
        arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        arrow.setDamage(arrowBaseDamage);

        if (playSound) {
            Sound sound = isHoldingCrossbow(shooter)
                    ? Sound.ITEM_CROSSBOW_SHOOT
                    : Sound.ENTITY_SKELETON_SHOOT;
            shooter.getWorld().playSound(
                    eye,
                    sound,
                    0.7f,
                    0.95f + random.nextFloat() * 0.25f
            );
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMobShootBow(EntityShootBowEvent event) {
        if (!enabled) {
            return;
        }
        if (event.getEntity() instanceof Mob mob && isArrowShooter(mob)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        if (!enabled || !conversionEnabled) {
            return;
        }
        if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.CUSTOM) {
            return;
        }
        LivingEntity entity = event.getEntity();
        if (entity instanceof Boss || BOSS_TYPE_NAMES.contains(entity.getType().name())) {
            return;
        }
        if (entity instanceof AbstractSkeleton) {
            return;
        }
        if (conversionOnlyHostile && !(entity instanceof Enemy)) {
            return;
        }

        Location loc = event.getLocation();
        World world = loc.getWorld();
        if (world == null) {
            return;
        }

        double chance = world.getEnvironment() == World.Environment.THE_END
                ? conversionEndChance
                : conversionDefaultChance;

        if (random.nextDouble() < chance) {
            event.setCancelled(true);
            world.spawnEntity(loc, EntityType.SKELETON, CreatureSpawnEvent.SpawnReason.CUSTOM);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("mgskeleton.admin")) {
            sender.sendMessage("§c你没有权限执行此命令。");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage("§e用法: /" + label + " <toggle|reload|status>");
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "toggle" -> {
                enabled = !enabled;
                getConfig().set("enabled", enabled);
                saveConfig();
                sender.sendMessage("§a机关枪小白已" + (enabled ? "开启" : "关闭") + "。");
            }
            case "reload" -> {
                loadSettings();
                startFireTask();
                sender.sendMessage("§a配置已重载！当前射速: 每 " + fireIntervalTicks + " tick 一发 ("
                        + String.format("%.1f", 20.0 / fireIntervalTicks) + " 发/秒)");
            }
            case "status" -> {
                sender.sendMessage("§e[MachineGunSkeleton] 状态: " + (enabled ? "§a开启" : "§c关闭"));
                sender.sendMessage("§7射速: 每 " + fireIntervalTicks + " tick ("
                        + String.format("%.1f", 20.0 / fireIntervalTicks) + " 发/秒), 基础箭伤: " + arrowBaseDamage
                        + ", 箭速: " + arrowSpeed + ", 射程: " + range);
                sender.sendMessage("§7刷新变小白: " + (conversionEnabled ? "开启" : "关闭")
                        + " (常规 " + Math.round(conversionDefaultChance * 100) + "%, 末地 "
                        + Math.round(conversionEndChance * 100) + "%)");
            }
            default -> sender.sendMessage("§e用法: /" + label + " <toggle|reload|status>");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1 && sender.hasPermission("mgskeleton.admin")) {
            List<String> options = List.of("toggle", "reload", "status");
            List<String> matches = new ArrayList<>();
            String prefix = args[0].toLowerCase();
            for (String opt : options) {
                if (opt.startsWith(prefix)) {
                    matches.add(opt);
                }
            }
            return matches;
        }
        return List.of();
    }
}
