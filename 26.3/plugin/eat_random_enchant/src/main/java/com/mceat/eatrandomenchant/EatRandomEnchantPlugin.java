package com.mceat.eatrandomenchant;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

public final class EatRandomEnchantPlugin extends JavaPlugin {

    public enum TargetMode {
        ANY_INVENTORY_ITEM,
        EQUIPPED_FIRST,
        ENCHANTABLE_ONLY
    }

    public enum StackMode {
        UPGRADE,
        ADD,
        HIGHEST,
        REPLACE
    }

    private boolean pluginEnabled;
    private boolean onlyEdible;
    private TargetMode targetMode;
    private double curseWeightMultiplier;
    private int minLevel;
    private int maxLevelOverride;
    private StackMode stackMode;
    private int maxStackedLevel;
    private boolean sendChatMessage;
    private boolean sendActionbar;
    private boolean playSound;

    private final List<Enchantment> allEnchantments = new ArrayList<>();
    private int curseCount;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadPluginSettings();

        PluginCommand cmd = getCommand("eatrandomenchant");
        if (cmd != null) {
            EatEnchantCommand handler = new EatEnchantCommand(this);
            cmd.setExecutor(handler);
            cmd.setTabCompleter(handler);
        }

        Bukkit.getPluginManager().registerEvents(new EatEnchantListener(this), this);
        getLogger().info("EatRandomEnchant enabled! Loaded " + allEnchantments.size()
                + " enchantments (including " + curseCount + " curses).");
    }

    public void reloadPluginSettings() {
        reloadConfig();
        FileConfiguration cfg = getConfig();

        this.pluginEnabled = cfg.getBoolean("enabled", true);
        this.onlyEdible = cfg.getBoolean("only-edible", true);
        this.targetMode = parseEnum(cfg.getString("target-mode"), TargetMode.class, TargetMode.ANY_INVENTORY_ITEM);
        this.curseWeightMultiplier = Math.max(0.0, cfg.getDouble("curse-weight-multiplier", 1.0));
        this.minLevel = Math.max(1, cfg.getInt("min-level", 1));
        this.maxLevelOverride = Math.max(0, cfg.getInt("max-level-override", 0));
        this.stackMode = parseEnum(cfg.getString("stack-mode"), StackMode.class, StackMode.UPGRADE);
        this.maxStackedLevel = Math.max(1, cfg.getInt("max-stacked-level", 10));
        this.sendChatMessage = cfg.getBoolean("send-chat-message", true);
        this.sendActionbar = cfg.getBoolean("send-actionbar", true);
        this.playSound = cfg.getBoolean("play-sound", true);

        allEnchantments.clear();
        curseCount = 0;
        Registry<Enchantment> registry = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT);
        for (Enchantment enchantment : registry) {
            allEnchantments.add(enchantment);
            if (enchantment.isCursed()) {
                curseCount++;
            }
        }
    }

    private <E extends Enum<E>> E parseEnum(String raw, Class<E> type, E fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            getLogger().warning("Invalid " + type.getSimpleName() + " value '" + raw + "', using " + fallback);
            return fallback;
        }
    }

    public boolean applyRandomEnchantment(Player player) {
        if (allEnchantments.isEmpty()) {
            return false;
        }

        Enchantment chosen = pickRandomEnchantment();
        if (chosen == null) {
            return false;
        }

        int rolledLevel = rollLevel(chosen);
        PlayerInventory inv = player.getInventory();
        int targetSlot = pickTargetSlot(inv, chosen);
        if (targetSlot < 0) {
            return false;
        }

        ItemStack targetItem = inv.getItem(targetSlot);
        if (targetItem == null || targetItem.getType().isAir()) {
            return false;
        }

        int finalLevel;
        if (targetItem.getType() == Material.ENCHANTED_BOOK
                && targetItem.getItemMeta() instanceof EnchantmentStorageMeta bookMeta) {
            int existing = bookMeta.getStoredEnchantLevel(chosen);
            finalLevel = computeFinalLevel(existing, rolledLevel);
            bookMeta.addStoredEnchant(chosen, finalLevel, true);
            targetItem.setItemMeta(bookMeta);
        } else {
            int existing = targetItem.getEnchantmentLevel(chosen);
            finalLevel = computeFinalLevel(existing, rolledLevel);
            targetItem.addUnsafeEnchantment(chosen, finalLevel);
        }

        inv.setItem(targetSlot, targetItem);
        Component itemNameComponent = resolveItemDisplayName(targetItem);

        notifyPlayer(player, itemNameComponent, chosen, finalLevel);
        return true;
    }

    private Enchantment pickRandomEnchantment() {
        double totalWeight = 0.0;
        for (Enchantment ench : allEnchantments) {
            totalWeight += ench.isCursed() ? curseWeightMultiplier : 1.0;
        }
        if (totalWeight <= 0.0) {
            return allEnchantments.get(ThreadLocalRandom.current().nextInt(allEnchantments.size()));
        }

        double roll = ThreadLocalRandom.current().nextDouble(totalWeight);
        double cumulative = 0.0;
        for (Enchantment ench : allEnchantments) {
            cumulative += ench.isCursed() ? curseWeightMultiplier : 1.0;
            if (roll < cumulative) {
                return ench;
            }
        }
        return allEnchantments.get(allEnchantments.size() - 1);
    }

    private int rollLevel(Enchantment enchantment) {
        int max = maxLevelOverride > 0 ? maxLevelOverride : Math.max(minLevel, enchantment.getMaxLevel());
        int min = Math.min(minLevel, max);
        if (min >= max) {
            return min;
        }
        return ThreadLocalRandom.current().nextInt(min, max + 1);
    }

    private int computeFinalLevel(int existing, int rolled) {
        if (existing <= 0) {
            return Math.min(maxStackedLevel, rolled);
        }
        int computed = switch (stackMode) {
            case UPGRADE -> (rolled <= existing) ? existing + 1 : rolled;
            case ADD -> existing + rolled;
            case HIGHEST -> Math.max(existing, rolled);
            case REPLACE -> rolled;
        };
        return Math.max(1, Math.min(maxStackedLevel, computed));
    }

    private int pickTargetSlot(PlayerInventory inv, Enchantment enchantment) {
        List<Integer> allNonEmpty = new ArrayList<>();
        List<Integer> equippedNonEmpty = new ArrayList<>();
        List<Integer> compatibleNonEmpty = new ArrayList<>();

        int heldSlot = inv.getHeldItemSlot();
        for (int slot = 0; slot <= 40; slot++) {
            ItemStack item = inv.getItem(slot);
            if (item == null || item.getType().isAir()) {
                continue;
            }
            allNonEmpty.add(slot);
            if (slot == heldSlot || slot >= 36) {
                equippedNonEmpty.add(slot);
            }
            if (item.getType() == Material.ENCHANTED_BOOK || enchantment.canEnchantItem(item)) {
                compatibleNonEmpty.add(slot);
            }
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        return switch (targetMode) {
            case EQUIPPED_FIRST -> {
                if (!equippedNonEmpty.isEmpty()) {
                    yield equippedNonEmpty.get(random.nextInt(equippedNonEmpty.size()));
                }
                yield allNonEmpty.isEmpty() ? -1 : allNonEmpty.get(random.nextInt(allNonEmpty.size()));
            }
            case ENCHANTABLE_ONLY -> compatibleNonEmpty.isEmpty()
                    ? -1
                    : compatibleNonEmpty.get(random.nextInt(compatibleNonEmpty.size()));
            case ANY_INVENTORY_ITEM -> allNonEmpty.isEmpty()
                    ? -1
                    : allNonEmpty.get(random.nextInt(allNonEmpty.size()));
        };
    }

    private Component resolveItemDisplayName(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null && meta.hasDisplayName() && meta.displayName() != null) {
            return meta.displayName();
        }
        return Component.translatable(item.getType());
    }

    private void notifyPlayer(Player player, Component itemName, Enchantment enchantment, int level) {
        boolean cursed = enchantment.isCursed();
        Component enchDisplay = enchantment.displayName(level)
                .color(cursed ? NamedTextColor.RED : NamedTextColor.AQUA);

        Component msg = Component.text("[随机附魔] ", NamedTextColor.GOLD)
                .append(itemName.colorIfAbsent(NamedTextColor.WHITE))
                .append(Component.text(" 获得了 ", NamedTextColor.GRAY))
                .append(enchDisplay);

        if (cursed) {
            msg = msg.append(Component.text(" [负面诅咒]", NamedTextColor.DARK_RED, TextDecoration.BOLD));
        }

        if (sendChatMessage) {
            player.sendMessage(msg);
        }
        if (sendActionbar) {
            player.sendActionBar(msg);
        }
        if (playSound) {
            if (cursed) {
                player.playSound(player.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, 0.75f, 1.1f);
            } else {
                player.playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 0.9f, 1.15f);
            }
        }
    }

    public boolean isPluginEnabled() {
        return pluginEnabled;
    }

    public void setPluginEnabled(boolean pluginEnabled) {
        this.pluginEnabled = pluginEnabled;
        getConfig().set("enabled", pluginEnabled);
        saveConfig();
    }

    public boolean isOnlyEdible() {
        return onlyEdible;
    }

    public int getTotalEnchantmentsCount() {
        return allEnchantments.size();
    }

    public int getCurseCount() {
        return curseCount;
    }

    public TargetMode getTargetMode() {
        return targetMode;
    }
}
