package speedboost;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 运行参数。指令修改后立即写回 config/speedboost.json。
 *
 * speedBonus 是「额外比例」：0.2 = 速度 ×1.2（等同速度 I 药水），1.0 = ×2。
 */
public final class SpeedBoostConfig {

    /** 移动速度加成比例，0.0–10.0，最多两位小数 */
    public static double speedBonus = 0.2D;
    /** 总开关 */
    public static boolean enabled = true;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static Path configPath;

    private SpeedBoostConfig() {
    }

    public static void load() {
        configPath = FabricLoader.getInstance().getConfigDir().resolve("speedboost.json");
        try {
            if (Files.exists(configPath)) {
                Data data = GSON.fromJson(Files.readString(configPath, StandardCharsets.UTF_8), Data.class);
                if (data != null) {
                    if (data.speedBonus != null) speedBonus = clamp(data.speedBonus, 0.0D, 10.0D);
                    if (data.enabled != null) enabled = data.enabled;
                }
            } else {
                save();
            }
        } catch (Exception e) {
            SpeedBoostMod.LOGGER.warn("[全体加速] 读取配置失败，使用默认值", e);
        }
    }

    public static void save() {
        try {
            if (configPath == null) {
                configPath = FabricLoader.getInstance().getConfigDir().resolve("speedboost.json");
            }
            Files.createDirectories(configPath.getParent());
            Data data = new Data();
            data.speedBonus = speedBonus;
            data.enabled = enabled;
            Files.writeString(configPath, GSON.toJson(data), StandardCharsets.UTF_8);
        } catch (Exception e) {
            SpeedBoostMod.LOGGER.warn("[全体加速] 保存配置失败", e);
        }
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    /** 配置文件结构 */
    public static class Data {
        public Double speedBonus;
        public Boolean enabled;
    }
}
