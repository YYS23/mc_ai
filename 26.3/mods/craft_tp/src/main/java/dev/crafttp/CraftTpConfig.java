package dev.crafttp;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class CraftTpConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public enum DimensionMode { TWO, THREE }

    /** 总开关 */
    public boolean enabled = true;
    /** 可用维度池：TWO = 主世界 + 下界，THREE = 再加末地 */
    public DimensionMode dimensionMode = DimensionMode.TWO;
    /** 每次随机传送换维度的概率 */
    public double crossDimensionChance = 0.10;
    /** 每次合成原地升空的概率 */
    public double liftChance = 0.05;
    /** 原地升空高度（格） */
    public int liftHeight = 100;
    /** 落点是下界时掉进虚空的概率 */
    public double netherVoidChance = 0.03;
    /** 合成后延迟多少 tick 传送（给背包同步留时间），2 tick = 0.1 秒 */
    public int teleportDelayTicks = 2;
    /** 两次传送之间的冷却（tick，20 tick = 1 秒） */
    public int cooldownTicks = 30;
    /** 末地随机采样半径（格） */
    public int endSearchRadius = 8000;
    /** 末地找陆地的最大尝试次数 */
    public int endMaxAttempts = 40;
    /** 普通落点安全搜索次数 */
    public int safeSearchAttempts = 8;
    /** 是否播放音效与粒子 */
    public boolean effects = false;

    public static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("crafttp.json");
    }

    public static CraftTpConfig load() {
        Path file = path();
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                CraftTpConfig loaded = GSON.fromJson(reader, CraftTpConfig.class);
                if (loaded != null) {
                    loaded.sanitize();
                    return loaded;
                }
            } catch (Exception e) {
                CraftTp.LOGGER.warn("读取 crafttp.json 失败，改用默认配置", e);
            }
        }
        CraftTpConfig fresh = new CraftTpConfig();
        fresh.save();
        return fresh;
    }

    public void save() {
        try {
            Path file = path();
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                GSON.toJson(this, writer);
            }
        } catch (Exception e) {
            CraftTp.LOGGER.warn("写入 crafttp.json 失败", e);
        }
    }

    public void sanitize() {
        crossDimensionChance = clamp(crossDimensionChance);
        liftChance = clamp(liftChance);
        netherVoidChance = clamp(netherVoidChance);
        liftHeight = Math.max(1, liftHeight);
        teleportDelayTicks = Math.max(0, teleportDelayTicks);
        cooldownTicks = Math.max(0, cooldownTicks);
        endSearchRadius = Math.max(256, endSearchRadius);
        endMaxAttempts = Math.max(1, endMaxAttempts);
        safeSearchAttempts = Math.max(1, safeSearchAttempts);
        if (dimensionMode == null) {
            dimensionMode = DimensionMode.TWO;
        }
    }

    private static double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}
