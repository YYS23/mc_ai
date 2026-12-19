package com.carvs.mcknockback;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.EnderDragonPart;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EvokerFangs;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityKnockbackByEntityEvent;
import org.bukkit.event.entity.EntityKnockbackEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.util.Vector;

import io.papermc.paper.event.player.PlayerFailMoveEvent;

/**
 * 所有敌对生物攻击玩家时，按可配置的“原版击退等级”把玩家击退。
 * 等级 1 约等于原版击退 I（水平约 2.5~3 格），等级 0 表示关闭。
 */
@SuppressWarnings({"removal", "deprecation"})
public final class McKnockbackPlugin extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {

    private static final int MAX_LEVEL = 100;
    private static final String PERMISSION = "mcknockback.admin";

    /** 原版击退附魔每一级给 ATTACK_KNOCKBACK 加 1，而 getKnockback() 会除以 2，所以 1 级 = 0.5 强度。 */
    private static final double STRENGTH_PER_LEVEL = 0.5D;

    /** 击退后允许客户端高速移动的时间窗口（tick），避免被服务端移动校验拉回。 */
    private static final int MOVE_GRACE_TICKS = 40;

    private int level = 20;
    private boolean includeProjectiles = true;
    private boolean skipWhenShielding = true;
    private boolean respectKnockbackResistance = true;
    private double verticalBoost = 0.4D;
    private double verticalPerStrength = 0.03D;
    private double verticalMax = 2.0D;
    private double horizontalMax = 15.0D;
    private boolean debug = false;

    /** 同一 tick 内记录“谁打了这个玩家”，用于没有来源实体的击退（如爆炸）。 */
    private final Map<UUID, AttackerStamp> lastAttacker = new HashMap<>();
    /** 同一 tick 只应用一次，避免原版“默认击退 + 额外击退”叠加。 */
    private final Map<UUID, Integer> lastAppliedTick = new HashMap<>();
    /** 记录最近一次自定义击退的 tick，用于放行移动校验。 */
    private final Map<UUID, Integer> lastKnockbackTick = new HashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadSettings();
        getServer().getPluginManager().registerEvents(this, this);

        PluginCommand command = getCommand("knockback");
        if (command == null) {
            getLogger().severe("plugin.yml 中缺少 knockback 指令定义，指令将不可用。");
        } else {
            command.setExecutor(this);
            command.setTabCompleter(this);
        }

        getLogger().info("已启用，当前击退等级 = " + level);
    }

    @Override
    public void onDisable() {
        lastAttacker.clear();
        lastAppliedTick.clear();
        lastKnockbackTick.clear();
        getLogger().info("已关闭。");
    }

    private void loadSettings() {
        level = clamp(getConfig().getInt("level", 20), 0, MAX_LEVEL);
        includeProjectiles = getConfig().getBoolean("include-projectiles", true);
        skipWhenShielding = getConfig().getBoolean("skip-when-shielding", true);
        respectKnockbackResistance = getConfig().getBoolean("respect-knockback-resistance", true);
        verticalBoost = clamp(getConfig().getDouble("vertical-boost", 0.4D), 0.0D, 2.0D);
        verticalPerStrength = clamp(getConfig().getDouble("vertical-per-strength", 0.03D), 0.0D, 0.5D);
        verticalMax = clamp(getConfig().getDouble("vertical-max", 2.0D), 0.0D, 5.0D);
        horizontalMax = clamp(getConfig().getDouble("horizontal-max", 15.0D), 0.0D, 100.0D);
        debug = getConfig().getBoolean("debug", false);
    }

    // ------------------------------------------------------------------
    // 击退处理
    // ------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onKnockback(EntityKnockbackEvent event) {
        if (level <= 0 || !(event.getEntity() instanceof Player player)) {
            return;
        }
        if (debug) {
            String source = event instanceof EntityKnockbackByEntityEvent byEntity
                    ? String.valueOf(byEntity.getSourceEntity())
                    : "null";
            getLogger().info("[debug] 击退事件: " + player.getName()
                    + ", cause=" + event.getCause() + ", source=" + source);
        }
        if (skipWhenShielding && event.getCause() == EntityKnockbackEvent.KnockbackCause.SHIELD_BLOCK) {
            debug("跳过：盾牌格挡");
            return;
        }

        GameMode gameMode = player.getGameMode();
        if (gameMode == GameMode.CREATIVE || gameMode == GameMode.SPECTATOR) {
            debug("跳过：游戏模式 " + gameMode);
            return;
        }
        if (player.isDead() || !player.isValid() || player.isInsideVehicle()) {
            debug("跳过：死亡/无效/骑乘");
            return;
        }

        Entity sourceEntity = null;
        if (event instanceof EntityKnockbackByEntityEvent byEntity) {
            sourceEntity = byEntity.getSourceEntity();
        }

        LivingEntity attacker = resolveAttacker(sourceEntity);
        boolean projectile = sourceEntity instanceof Projectile;

        if (!(attacker instanceof Enemy) && sourceEntity == null) {
            AttackerStamp stamp = lastAttacker.get(player.getUniqueId());
            if (stamp != null && stamp.tick == Bukkit.getCurrentTick()) {
                attacker = resolveAttacker(Bukkit.getEntity(stamp.attackerId));
                projectile = stamp.projectile;
            }
        }

        if (!(attacker instanceof Enemy)) {
            debug("跳过：来源不是敌对生物 source=" + sourceEntity);
            return;
        }
        if (!includeProjectiles && projectile) {
            debug("跳过：远程攻击已关闭");
            return;
        }

        int currentTick = Bukkit.getCurrentTick();
        Integer applied = lastAppliedTick.get(player.getUniqueId());
        if (applied != null && applied.intValue() == currentTick) {
            // 原版一次攻击可能触发“默认击退 + 额外击退”两次，第二次取消，保证一次攻击只结算一次。
            debug("跳过：同一 tick 的第二次击退");
            event.setCancelled(true);
            return;
        }
        lastAppliedTick.put(player.getUniqueId(), currentTick);

        applyKnockback(player, attacker, event);
    }

    private void applyKnockback(Player player, LivingEntity attacker, EntityKnockbackEvent event) {
        Vector vector = computeKnockback(player, attacker);
        if (vector == null) {
            debug("跳过：击退强度为 0（击退抗性满级或配置异常）");
            return;
        }
        event.setFinalKnockback(vector);
        lastKnockbackTick.put(player.getUniqueId(), Bukkit.getCurrentTick());
        debug("应用击退: " + player.getName() + " <- " + attacker.getType() + " vector=" + format(vector));
        getLogger().fine("击退 " + player.getName() + "：来源 " + attacker.getType() + "，等级 " + level);
    }

    private Vector computeKnockback(Player player, LivingEntity attacker) {
        double resistance = 0.0D;
        if (respectKnockbackResistance) {
            AttributeInstance attribute = player.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
            if (attribute != null) {
                resistance = clamp(attribute.getValue(), 0.0D, 1.0D);
            }
        }

        double strength = level * STRENGTH_PER_LEVEL * (1.0D - resistance);
        if (strength <= 0.0D) {
            return null;
        }

        Location victim = player.getLocation();
        Location source = attacker.getLocation();
        if (source == null || source.getWorld() == null) {
            return null;
        }
        double dx = victim.getX() - source.getX();
        double dz = victim.getZ() - source.getZ();
        double horizontalLength = Math.sqrt(dx * dx + dz * dz);
        if (horizontalLength < 1.0E-4D) {
            double angle = Math.random() * Math.PI * 2.0D;
            dx = Math.cos(angle);
            dz = Math.sin(angle);
        } else {
            dx /= horizontalLength;
            dz /= horizontalLength;
        }

        // 水平方向保留原版“一半旧速度 + 击退”的形状；数值过大时用 horizontal-max 限速，
        // 避免一 tick 跨几十格导致客户端/服务端移动校验、区块加载跟不上，看起来像瞬移。
        double horizontalStrength = horizontalMax > 0.0D
                ? Math.min(strength, horizontalMax)
                : strength;
        Vector current = player.getVelocity();
        double x = current.getX() / 2.0D + dx * horizontalStrength;
        double z = current.getZ() / 2.0D + dz * horizontalStrength;

        // 竖直上挑不再固定 0.4：随等级增长并设上限，高等级会明显飞起来，同时保留抛物线手感。
        double y = verticalBoost + strength * verticalPerStrength;
        y = Math.min(verticalMax, Math.max(0.0D, y));
        return new Vector(x, y, z);
    }

    /**
     * 原版把药水、唤魔者尖牙等 magic 伤害标记为 no_knockback，不会触发击退事件，
     * 这里补一次，保证这类敌对攻击也按配置等级击退。
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMagicDamage(EntityDamageByEntityEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.MAGIC) {
            return;
        }
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (level <= 0 || player.isDead() || !player.isValid() || player.isInsideVehicle()) {
            return;
        }
        GameMode gameMode = player.getGameMode();
        if (gameMode == GameMode.CREATIVE || gameMode == GameMode.SPECTATOR) {
            return;
        }
        LivingEntity attacker = resolveAttacker(event.getDamager());
        if (!(attacker instanceof Enemy)) {
            debug("跳过魔法伤害：来源不是敌对生物 " + event.getDamager());
            return;
        }
        if (!includeProjectiles && event.getDamager() instanceof Projectile) {
            return;
        }
        int currentTick = Bukkit.getCurrentTick();
        Integer applied = lastAppliedTick.get(player.getUniqueId());
        if (applied != null && applied.intValue() == currentTick) {
            return;
        }
        Vector vector = computeKnockback(player, attacker);
        if (vector == null) {
            return;
        }
        lastAppliedTick.put(player.getUniqueId(), currentTick);
        lastKnockbackTick.put(player.getUniqueId(), currentTick);
        player.setVelocity(vector);
        debug("应用魔法击退: " + player.getName() + " <- " + attacker.getType() + " vector=" + format(vector));
        getLogger().fine("魔法击退 " + player.getName() + "：来源 " + attacker.getType() + "，等级 " + level);
    }

    /**
     * 同 tick 内的伤害记录：没有来源实体的击退（比如某些爆炸）用它回溯攻击者。
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        LivingEntity attacker = resolveAttacker(event.getDamager());
        if (attacker instanceof Enemy) {
            lastAttacker.put(player.getUniqueId(),
                    new AttackerStamp(Bukkit.getCurrentTick(), attacker.getUniqueId(),
                            event.getDamager() instanceof Projectile));
        }
    }

    /**
     * 20 级的击退速度远超原版，会触发服务端“移动过快/移动错误”校验并把玩家拉回。
     * 这里只对刚被击退的玩家短时间放行。
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onFailMove(PlayerFailMoveEvent event) {
        PlayerFailMoveEvent.FailReason reason = event.getFailReason();
        if (reason != PlayerFailMoveEvent.FailReason.MOVED_TOO_QUICKLY
                && reason != PlayerFailMoveEvent.FailReason.MOVED_WRONGLY
                && reason != PlayerFailMoveEvent.FailReason.CLIPPED_INTO_BLOCK) {
            return;
        }
        Integer tick = lastKnockbackTick.get(event.getPlayer().getUniqueId());
        if (tick == null || Bukkit.getCurrentTick() - tick.intValue() > MOVE_GRACE_TICKS) {
            return;
        }
        event.setAllowed(true);
        event.setLogWarning(false);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        lastAttacker.remove(playerId);
        lastAppliedTick.remove(playerId);
        lastKnockbackTick.remove(playerId);
    }

    // ------------------------------------------------------------------
    // 工具
    // ------------------------------------------------------------------

    private LivingEntity resolveAttacker(Entity entity) {
        if (entity == null) {
            return null;
        }
        if (entity instanceof Projectile projectile) {
            ProjectileSource shooter = projectile.getShooter();
            return shooter instanceof LivingEntity living ? living : null;
        }
        if (entity instanceof EvokerFangs fangs) {
            return fangs.getOwner();
        }
        if (entity instanceof EnderDragonPart part) {
            return part.getParent();
        }
        return entity instanceof LivingEntity living ? living : null;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private void debug(String message) {
        if (debug) {
            getLogger().info("[debug] " + message);
        }
    }

    private static String format(Vector vector) {
        return String.format(Locale.ROOT, "(%.2f, %.2f, %.2f)",
                vector.getX(), vector.getY(), vector.getZ());
    }

    private record AttackerStamp(int tick, UUID attackerId, boolean projectile) {
    }

    // ------------------------------------------------------------------
    // 指令
    // ------------------------------------------------------------------

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage("§c你没有权限使用这个指令。");
            return true;
        }

        if (args.length == 0) {
            sendStatus(sender);
            sender.sendMessage("§7用法: /" + label + " <0-" + MAX_LEVEL + "|info|reload>");
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if ("info".equals(sub)) {
            sendStatus(sender);
            return true;
        }
        if ("reload".equals(sub)) {
            reloadConfig();
            loadSettings();
            sender.sendMessage("§a配置已重载，当前击退等级: §e" + level);
            getLogger().info("配置已重载，击退等级 = " + level);
            return true;
        }

        int value;
        try {
            value = Integer.parseInt(args[0]);
        } catch (NumberFormatException exception) {
            sender.sendMessage("§c等级必须是 0-" + MAX_LEVEL + " 的整数。");
            return true;
        }
        if (value < 0 || value > MAX_LEVEL) {
            sender.sendMessage("§c等级超出范围，只能是 0-" + MAX_LEVEL + "。");
            return true;
        }

        level = value;
        getConfig().set("level", level);
        saveConfig();
        if (level == 0) {
            sender.sendMessage("§e击退已关闭（等级 0）。");
        } else {
            sender.sendMessage("§a击退等级已设为 §e" + level + "§a。");
        }
        getLogger().info(sender.getName() + " 将击退等级设为 " + level);
        return true;
    }

    private void sendStatus(CommandSender sender) {
        sender.sendMessage("§6McKnockback §7当前击退等级: §e" + level + (level == 0 ? " §7(已关闭)" : ""));
        sender.sendMessage("§7来源: 敌对生物近战" + (includeProjectiles ? " + 远程" : "")
                + "，盾牌格挡" + (skipWhenShielding ? "免击退" : "仍击退"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            return List.of();
        }
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        List<String> suggestions = new ArrayList<>();
        for (String option : List.of("info", "reload", String.valueOf(level))) {
            if (option.startsWith(prefix)) {
                suggestions.add(option);
            }
        }
        return suggestions;
    }
}
