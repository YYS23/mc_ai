package craftbomb;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 运行参数。指令修改后会立即写回 config/craftbomb.json。
 */
public final class CraftBombConfig {

    /** 打开工作台界面后多少秒爆炸 */
    public static double delaySeconds = 2.8D;
    /** 爆炸威力：普通苦力怕 3.0，闪电苦力怕 6.0 */
    public static float power = 6.0F;
    /** 爆炸后冷却多少秒（期间重新打开不会立刻爆） */
    public static double cooldownSeconds = 5.0D;
    /** 是否产生火焰（闪电苦力怕为 false） */
    public static boolean fire = false;
    /** 总开关 */
    public static boolean enabled = true;
    /** 禁用配方书（客户端按钮 + 服务端放置配方） */
    public static boolean disableRecipeBook = true;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static Path configPath;

    private CraftBombConfig() {
    }

    public static int delayTicks() {
        return Math.max(1, (int) Math.round(delaySeconds * 20.0D));
    }

    public static int cooldownTicks() {
        return Math.max(0, (int) Math.round(cooldownSeconds * 20.0D));
    }

    public static void load() {
        configPath = FabricLoader.getInstance().getConfigDir().resolve("craftbomb.json");
        try {
            if (Files.exists(configPath)) {
                Data data = GSON.fromJson(Files.readString(configPath, StandardCharsets.UTF_8), Data.class);
                if (data != null) {
                    if (data.delaySeconds != null) delaySeconds = clamp(data.delaySeconds, 0.1D, 60.0D);
                    if (data.power != null) power = (float) clamp(data.power, 0.0D, 100.0D);
                    if (data.cooldownSeconds != null) cooldownSeconds = clamp(data.cooldownSeconds, 0.0D, 60.0D);
                    if (data.fire != null) fire = data.fire;
                    if (data.enabled != null) enabled = data.enabled;
                    if (data.disableRecipeBook != null) disableRecipeBook = data.disableRecipeBook;
                }
            } else {
                save();
            }
        } catch (Exception e) {
            CraftBombMod.LOGGER.warn("[工作台炸弹] 读取配置失败，使用默认值", e);
        }
    }

    public static void save() {
        try {
            if (configPath == null) {
                configPath = FabricLoader.getInstance().getConfigDir().resolve("craftbomb.json");
            }
            Files.createDirectories(configPath.getParent());
            Data data = new Data();
            data.delaySeconds = delaySeconds;
            data.power = power;
            data.cooldownSeconds = cooldownSeconds;
            data.fire = fire;
            data.enabled = enabled;
            data.disableRecipeBook = disableRecipeBook;
            Files.writeString(configPath, GSON.toJson(data), StandardCharsets.UTF_8);
        } catch (Exception e) {
            CraftBombMod.LOGGER.warn("[工作台炸弹] 保存配置失败", e);
        }
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    /** 配置文件结构 */
    public static class Data {
        public Double delaySeconds;
        public Float power;
        public Double cooldownSeconds;
        public Boolean fire;
        public Boolean enabled;
        public Boolean disableRecipeBook;
    }
}
