package groundfriction;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 运行参数。指令修改后立即写回 config/groundfriction.json。
 *
 * friction 的语义：每 tick 保留的速度比例。原版方块 0.6，冰 0.98，1.0 表示完全不减速。
 */
public final class GroundFrictionConfig {

    /** 统一地面摩擦值，0.0–1.0，最多三位小数 */
    public static double friction = 0.999D;
    /** 总开关 */
    public static boolean enabled = true;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static Path configPath;

    private GroundFrictionConfig() {
    }

    public static void load() {
        configPath = FabricLoader.getInstance().getConfigDir().resolve("groundfriction.json");
        try {
            if (Files.exists(configPath)) {
                Data data = GSON.fromJson(Files.readString(configPath, StandardCharsets.UTF_8), Data.class);
                if (data != null) {
                    if (data.friction != null) friction = clamp(data.friction, 0.0D, 1.0D);
                    if (data.enabled != null) enabled = data.enabled;
                }
            } else {
                save();
            }
        } catch (Exception e) {
            GroundFrictionMod.LOGGER.warn("[地面摩擦] 读取配置失败，使用默认值", e);
        }
    }

    public static void save() {
        try {
            if (configPath == null) {
                configPath = FabricLoader.getInstance().getConfigDir().resolve("groundfriction.json");
            }
            Files.createDirectories(configPath.getParent());
            Data data = new Data();
            data.friction = friction;
            data.enabled = enabled;
            Files.writeString(configPath, GSON.toJson(data), StandardCharsets.UTF_8);
        } catch (Exception e) {
            GroundFrictionMod.LOGGER.warn("[地面摩擦] 保存配置失败", e);
        }
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    /** 配置文件结构 */
    public static class Data {
        public Double friction;
        public Boolean enabled;
    }
}
