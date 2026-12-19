package tntdig;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 运行参数。两个功能各有一套配置，互不影响。
 * 指令修改开关后立即写回 config/tntdig.json。
 */
public final class TntDigConfig {

    /** 需求 1：玩家破坏方块后生成点燃的 TNT */
    public static BreakTnt breakTnt = new BreakTnt();
    /** 需求 2：所有生物获得苦力怕行为 */
    public static CreeperAll creeperAll = new CreeperAll();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static Path configPath;

    private TntDigConfig() {
    }

    public static void load() {
        configPath = FabricLoader.getInstance().getConfigDir().resolve("tntdig.json");
        boolean missing = false;
        try {
            if (Files.exists(configPath)) {
                Data data = GSON.fromJson(Files.readString(configPath, StandardCharsets.UTF_8), Data.class);
                if (data != null) {
                    if (data.breakTnt != null) breakTnt = data.breakTnt;
                    if (data.creeperAll != null) creeperAll = data.creeperAll;
                }
            } else {
                missing = true;
            }
            sanitize();
            if (missing) save();
        } catch (Exception e) {
            TntDigMod.LOGGER.warn("[TNT世界] 读取配置失败，使用默认值", e);
            sanitize();
        }
    }

    public static void save() {
        try {
            if (configPath == null) {
                configPath = FabricLoader.getInstance().getConfigDir().resolve("tntdig.json");
            }
            Files.createDirectories(configPath.getParent());
            Data data = new Data();
            data.breakTnt = breakTnt;
            data.creeperAll = creeperAll;
            Files.writeString(configPath, GSON.toJson(data), StandardCharsets.UTF_8);
        } catch (Exception e) {
            TntDigMod.LOGGER.warn("[TNT世界] 保存配置失败", e);
        }
    }

    private static void sanitize() {
        if (breakTnt == null) breakTnt = new BreakTnt();
        if (creeperAll == null) creeperAll = new CreeperAll();

        breakTnt.fuseTicks = clamp(breakTnt.fuseTicks, 0, 72000);

        creeperAll.detectRange = clamp(creeperAll.detectRange, 8.0D, 128.0D);
        creeperAll.triggerRange = clamp(creeperAll.triggerRange, 1.0D, 16.0D);
        creeperAll.escapeRange = clamp(creeperAll.escapeRange, creeperAll.triggerRange, 32.0D);
        creeperAll.fuseTicks = clamp(creeperAll.fuseTicks, 1, 200);
        creeperAll.explosionPower = clamp(creeperAll.explosionPower, 0.0D, 10.0D);
        creeperAll.chaseSpeed = clamp(creeperAll.chaseSpeed, 0.0D, 3.0D);

        if (creeperAll.excludedEntities == null) {
            creeperAll.excludedEntities = new ArrayList<>();
        }
        List<String> cleaned = new ArrayList<>();
        for (String entry : creeperAll.excludedEntities) {
            if (entry == null) continue;
            String id = entry.trim().toLowerCase(Locale.ROOT);
            if (id.isEmpty() || cleaned.contains(id)) continue;
            cleaned.add(id);
        }
        if (cleaned.isEmpty()) {
            cleaned.add("minecraft:blaze");
            cleaned.add("minecraft:ender_dragon");
        }
        creeperAll.excludedEntities = cleaned;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    /** 配置文件结构 */
    public static class Data {
        public BreakTnt breakTnt;
        public CreeperAll creeperAll;
    }

    public static class BreakTnt {
        /** 总开关 */
        public boolean enabled = true;
        /** 引信 tick，80 = 原版 4 秒；0 = 破方块立刻爆 */
        public int fuseTicks = 80;
        /** 创造模式破坏方块是否也生成 TNT */
        public boolean includeCreative = true;

        public BreakTnt() {
        }
    }

    public static class CreeperAll {
        /** 总开关 */
        public boolean enabled = true;
        /** 发现玩家的最大距离（格） */
        public double detectRange = 32.0D;
        /** 进入引爆的距离（格），参考原版苦力怕 3 格 */
        public double triggerRange = 3.0D;
        /** 玩家拉开到该距离（格）取消引信，参考原版苦力怕 7 格 */
        public double escapeRange = 7.0D;
        /** 引爆前摇 tick，30 = 原版苦力怕 1.5 秒 */
        public int fuseTicks = 30;
        /** 爆炸威力，3.0 = 原版苦力怕 */
        public double explosionPower = 3.0D;
        /** 追踪时的移动速度倍率 */
        public double chaseSpeed = 1.0D;
        /** 是否追创造模式玩家 */
        public boolean trackCreativePlayers = true;
        /** 额外排除的生物 ID；烈焰人、末影龙在代码里强制排除 */
        public List<String> excludedEntities = new ArrayList<>(List.of("minecraft:blaze", "minecraft:ender_dragon"));

        public CreeperAll() {
        }
    }
}
