package com.carvs.mcsmall;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * 把所有非玩家生物缩小到配置的体型倍率。
 * 支持用 type-scales 给特定生物单独设倍率（例如末影龙别缩得太小）。
 */
public final class McSmallPlugin extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {

    private static final double MIN_SCALE = 0.0625D;
    private static final double MAX_SCALE = 16.0D;

    private boolean enabled = true;
    private double scale = 0.35D;
    private boolean affectPlayers = false;
    private boolean skipArmorStands = true;
    private boolean scaleHealth = false;
    private boolean scaleDamage = false;
    private int sweepIntervalTicks = 200;
    private final Set<String> skipTypes = new HashSet<>();
    private final Map<String, Double> typeScales = new HashMap<>();

    private NamespacedKey origHealthKey;
    private NamespacedKey origDamageKey;
    private NamespacedKey managedKey;
    private BukkitTask sweepTask;
    private int lastApplied;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        origHealthKey = new NamespacedKey(this, "orig_max_health");
        origDamageKey = new NamespacedKey(this, "orig_attack_damage");
        managedKey = new NamespacedKey(this, "managed");
        loadSettings();

        getServer().getPluginManager().registerEvents(this, this);

        org.bukkit.command.PluginCommand command = getCommand("small");
        if (command != null) {
            command.setExecutor(this);
            command.setTabCompleter(this);
        } else {
            getLogger().warning("plugin.yml 里没有注册 small 命令，/small 不可用。");
        }

        if (!enabled) {
            getLogger().info("已加载，但配置为禁用（enabled: false）。");
            return;
        }

        lastApplied = refreshAll();
        getLogger().info("已启用：默认体型倍率 = " + format(scale)
                + "，单独设置的生物 " + typeScales.size() + " 种，启动时处理 " + lastApplied + " 个生物。");
        scheduleSweep();
    }

    @Override
    public void onDisable() {
        if (sweepTask != null) {
            sweepTask.cancel();
            sweepTask = null;
        }
        try {
            restoreAll();
        } catch (Exception exception) {
            getLogger().warning("关闭时还原生物体型失败: " + exception.getMessage());
        }
        getLogger().info("已关闭。");
    }

    // ---------------------------------------------------------------- 配置

    private void loadSettings() {
        enabled = getConfig().getBoolean("enabled", true);
        scale = clamp(getConfig().getDouble("scale", 0.35D));
        affectPlayers = getConfig().getBoolean("affect-players", false);
        skipArmorStands = getConfig().getBoolean("skip-armor-stands", true);
        scaleHealth = getConfig().getBoolean("scale-health", false);
        scaleDamage = getConfig().getBoolean("scale-damage", false);
        sweepIntervalTicks = Math.max(0, getConfig().getInt("sweep-interval-ticks", 200));

        skipTypes.clear();
        for (String raw : getConfig().getStringList("skip-types")) {
            if (raw != null && !raw.isBlank()) {
                skipTypes.add(normalizeType(raw));
            }
        }

        typeScales.clear();
        ConfigurationSection section = getConfig().getConfigurationSection("type-scales");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                typeScales.put(normalizeType(key), clamp(section.getDouble(key, scale)));
            }
        }
    }

    private void scheduleSweep() {
        if (sweepTask != null) {
            sweepTask.cancel();
            sweepTask = null;
        }
        if (sweepIntervalTicks > 0 && enabled) {
            sweepTask = Bukkit.getScheduler().runTaskTimer(
                    this, this::refreshAll, sweepIntervalTicks, sweepIntervalTicks);
        }
    }

    // ---------------------------------------------------------------- 事件

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        if (!enabled) {
            return;
        }
        applyIfNeeded(event.getEntity());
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

    // ---------------------------------------------------------------- 核心

    /** 遍历所有已加载世界的生物补齐体型，返回本次改动的数量。 */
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
        lastApplied = applied;
        return applied;
    }

    private boolean applyIfNeeded(LivingEntity entity) {
        if (entity instanceof Player && !affectPlayers) {
            return false;
        }
        if (entity instanceof ArmorStand && skipArmorStands) {
            return false;
        }
        String typeKey = typeKey(entity);
        if (skipTypes.contains(typeKey)) {
            return false;
        }

        AttributeInstance scaleAttribute = entity.getAttribute(Attribute.SCALE);
        if (scaleAttribute == null) {
            return false;
        }

        double target = targetScale(typeKey);
        boolean changed = false;
        if (Math.abs(scaleAttribute.getBaseValue() - target) > 1.0E-4D) {
            scaleAttribute.setBaseValue(target);
            changed = true;
        }
        if (!hasManagedMark(entity)) {
            markManaged(entity);
            changed = true;
        }

        if (scaleHealth && scaleAttributeFor(entity, Attribute.MAX_HEALTH, origHealthKey, target)) {
            changed = true;
        }
        if (scaleDamage && scaleAttributeFor(entity, Attribute.ATTACK_DAMAGE, origDamageKey, target)) {
            changed = true;
        }
        return changed;
    }

    private double targetScale(String typeKey) {
        Double specific = typeScales.get(typeKey);
        return specific != null ? clamp(specific) : scale;
    }

    /**
     * 把某个属性按体型等比缩放。原始值记在 PDC 里，避免重复应用时越缩越小。
     */
    private boolean scaleAttributeFor(LivingEntity entity, Attribute attribute, NamespacedKey key, double factor) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) {
            return false;
        }

        PersistentDataContainer container = entity.getPersistentDataContainer();
        Double original = container.get(key, PersistentDataType.DOUBLE);
        if (original == null) {
            original = instance.getBaseValue();
            container.set(key, PersistentDataType.DOUBLE, original);
        }

        double min = attribute == Attribute.MAX_HEALTH ? 1.0D : 0.0D;
        double target = Math.max(min, original * factor);
        if (Math.abs(instance.getBaseValue() - target) <= 1.0E-4D) {
            return false;
        }

        instance.setBaseValue(target);
        if (attribute == Attribute.MAX_HEALTH && entity.getHealth() > target) {
            entity.setHealth(target);
        }
        return true;
    }

    private boolean hasManagedMark(LivingEntity entity) {
        Byte mark = entity.getPersistentDataContainer().get(managedKey, PersistentDataType.BYTE);
        return mark != null && mark == 1;
    }

    private void markManaged(LivingEntity entity) {
        entity.getPersistentDataContainer().set(managedKey, PersistentDataType.BYTE, (byte) 1);
    }

    /** 插件关闭时把体型和血量/攻击力还原。 */
    private void restoreAll() {
        for (World world : Bukkit.getWorlds()) {
            for (LivingEntity entity : world.getLivingEntities()) {
                if (!hasManagedMark(entity)) {
                    continue;
                }
                AttributeInstance scaleAttribute = entity.getAttribute(Attribute.SCALE);
                if (scaleAttribute != null) {
                    scaleAttribute.setBaseValue(1.0D);
                }
                restoreAttribute(entity, Attribute.MAX_HEALTH, origHealthKey);
                restoreAttribute(entity, Attribute.ATTACK_DAMAGE, origDamageKey);
                entity.getPersistentDataContainer().remove(managedKey);
            }
        }
    }

    private void restoreAttribute(LivingEntity entity, Attribute attribute, NamespacedKey key) {
        AttributeInstance instance = entity.getAttribute(attribute);
        PersistentDataContainer container = entity.getPersistentDataContainer();
        Double original = container.get(key, PersistentDataType.DOUBLE);
        if (instance == null || original == null) {
            return;
        }
        instance.setBaseValue(original);
        if (attribute == Attribute.MAX_HEALTH && entity.getHealth() > original) {
            entity.setHealth(original);
        }
        container.remove(key);
    }

    // ---------------------------------------------------------------- 命令

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendInfo(sender);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "info" -> sendInfo(sender);
            case "reload" -> {
                reloadConfig();
                loadSettings();
                scheduleSweep();
                int applied = refreshAll();
                sender.sendMessage("[McSmall] 配置已重载，重新处理 " + applied + " 个生物。");
            }
            case "rescan" -> {
                int applied = refreshAll();
                sender.sendMessage("[McSmall] 已扫描，重新处理 " + applied + " 个生物。");
            }
            case "scale" -> handleScale(sender, args);
            case "type" -> handleType(sender, args);
            default -> sender.sendMessage("[McSmall] 用法: /small <info|scale <倍率>|type <生物> <倍率|reset>|reload|rescan>");
        }
        return true;
    }

    private void handleScale(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("[McSmall] 用法: /small scale <倍率>，范围 " + MIN_SCALE + " ~ " + MAX_SCALE);
            return;
        }
        double value;
        try {
            value = Double.parseDouble(args[1]);
        } catch (NumberFormatException exception) {
            sender.sendMessage("[McSmall] 不是有效的数字: " + args[1]);
            return;
        }
        if (value < MIN_SCALE || value > MAX_SCALE) {
            sender.sendMessage("[McSmall] 倍率需要在 " + MIN_SCALE + " ~ " + MAX_SCALE + " 之间。");
            return;
        }
        scale = value;
        getConfig().set("scale", value);
        saveConfig();
        int applied = refreshAll();
        sender.sendMessage("[McSmall] 默认体型倍率已设为 " + format(scale) + "，重新处理 " + applied + " 个生物。");
    }

    private void handleType(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("[McSmall] 用法: /small type <生物> <倍率|reset>，例如 /small type ender_dragon 0.5");
            return;
        }
        String type = normalizeType(args[1]);
        if (args.length == 2) {
            Double value = typeScales.get(type);
            sender.sendMessage("[McSmall] " + type + " 的倍率 = " + (value == null ? "未单独设置" : format(value)));
            return;
        }

        String raw = args[2].toLowerCase(Locale.ROOT);
        if (raw.equals("reset") || raw.equals("remove")) {
            typeScales.remove(type);
            getConfig().set("type-scales." + type, null);
            saveConfig();
            int applied = refreshAll();
            sender.sendMessage("[McSmall] 已取消 " + type + " 的单独倍率，重新处理 " + applied + " 个生物。");
            return;
        }

        double value;
        try {
            value = Double.parseDouble(args[2]);
        } catch (NumberFormatException exception) {
            sender.sendMessage("[McSmall] 不是有效的数字: " + args[2]);
            return;
        }
        if (value < MIN_SCALE || value > MAX_SCALE) {
            sender.sendMessage("[McSmall] 倍率需要在 " + MIN_SCALE + " ~ " + MAX_SCALE + " 之间。");
            return;
        }
        typeScales.put(type, value);
        getConfig().set("type-scales." + type, value);
        saveConfig();
        int applied = refreshAll();
        sender.sendMessage("[McSmall] " + type + " 的倍率已设为 " + format(value)
                + "，重新处理 " + applied + " 个生物。");
    }

    private void sendInfo(CommandSender sender) {
        int living = 0;
        for (World world : Bukkit.getWorlds()) {
            living += world.getLivingEntities().size();
        }
        String specifics = typeScales.isEmpty() ? "无" : typeScales.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + format(entry.getValue()))
                .reduce((a, b) -> a + "," + b)
                .orElse("无");
        sender.sendMessage("[McSmall] 状态: " + (enabled ? "启用" : "禁用")
                + "，默认倍率 = " + format(scale)
                + "，单独倍率 = " + specifics
                + "，缩放玩家 = " + affectPlayers
                + "，缩放血量 = " + scaleHealth
                + "，缩放攻击力 = " + scaleDamage
                + "，跳过类型 = " + (skipTypes.isEmpty() ? "无" : String.join(",", skipTypes))
                + "，补齐间隔 = " + sweepIntervalTicks + " tick"
                + "，已加载生物 " + living + " 个，上次处理 " + lastApplied + " 个。");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>(Arrays.asList("info", "scale", "type", "reload", "rescan"));
            String prefix = args[0].toLowerCase(Locale.ROOT);
            options.removeIf(option -> !option.startsWith(prefix));
            return options;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("scale")) {
            return Arrays.asList("0.2", "0.35", "0.5", "0.75", "1.0");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("type")) {
            return Arrays.asList("ender_dragon", "wither", "zombie", "creeper", "cow");
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("type")) {
            return Arrays.asList("0.2", "0.35", "0.5", "0.75", "reset");
        }
        return List.of();
    }

    // ---------------------------------------------------------------- 工具

    private static String typeKey(LivingEntity entity) {
        return entity.getType().getKey().getKey().toLowerCase(Locale.ROOT);
    }

    private static String normalizeType(String raw) {
        return raw.trim().toLowerCase(Locale.ROOT).replace("minecraft:", "");
    }

    private static double clamp(double value) {
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, value));
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.3f", value);
    }
}
