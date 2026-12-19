package craftbomb.paper;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 运行参数，持久化在 plugins/CraftBombPaper/config.yml。
 */
public final class CraftBombSettings {

    private final JavaPlugin plugin;

    /** 打开工作台界面后多少秒爆炸 */
    double delaySeconds = 2.8D;
    /** 爆炸威力：普通苦力怕 3.0，闪电苦力怕 6.0 */
    float power = 6.0F;
    /** 爆炸后冷却多少秒 */
    double cooldownSeconds = 5.0D;
    /** 是否产生火焰 */
    boolean fire = false;
    /** 总开关 */
    boolean enabled = true;
    /** 生效玩家（小写玩家名或 UUID 字符串） */
    final List<String> players = new ArrayList<>();

    public CraftBombSettings(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    void load() {
        plugin.reloadConfig();
        var config = plugin.getConfig();

        delaySeconds = clamp(config.getDouble("delaySeconds", 2.8D), 0.1D, 60.0D);
        power = (float) clamp(config.getDouble("power", 6.0D), 0.0D, 100.0D);
        cooldownSeconds = clamp(config.getDouble("cooldownSeconds", 5.0D), 0.0D, 60.0D);
        fire = config.getBoolean("fire", false);
        enabled = config.getBoolean("enabled", true);

        players.clear();
        for (String entry : config.getStringList("players")) {
            addEntry(entry);
        }
    }

    void save() {
        var config = plugin.getConfig();
        config.set("delaySeconds", delaySeconds);
        config.set("power", power);
        config.set("cooldownSeconds", cooldownSeconds);
        config.set("fire", fire);
        config.set("enabled", enabled);
        config.set("players", new ArrayList<>(players));
        plugin.saveConfig();
    }

    int delayTicks() {
        return Math.max(1, (int) Math.round(delaySeconds * 20.0D));
    }

    int cooldownTicks() {
        return Math.max(0, (int) Math.round(cooldownSeconds * 20.0D));
    }

    boolean isTarget(Player player) {
        String name = player.getName().toLowerCase(Locale.ROOT);
        return players.contains(name) || players.contains(player.getUniqueId().toString());
    }

    boolean addPlayer(String raw) {
        String entry = normalize(raw);
        if (entry == null || players.contains(entry)) {
            return false;
        }
        players.add(entry);
        save();
        return true;
    }

    boolean removePlayer(String raw) {
        String entry = normalize(raw);
        if (entry == null) {
            return false;
        }
        boolean removed = players.remove(entry);
        if (!removed) {
            // 允许用大写名字删掉小写存储的条目
            removed = players.removeIf(value -> value.equalsIgnoreCase(entry));
        }
        if (removed) {
            save();
        }
        return removed;
    }

    String describePlayers() {
        return players.isEmpty() ? "（未指定，暂不生效）" : String.join(", ", players);
    }

    private void addEntry(String raw) {
        String entry = normalize(raw);
        if (entry != null && !players.contains(entry)) {
            players.add(entry);
        }
    }

    private static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        if (text.isEmpty()) {
            return null;
        }
        return text.toLowerCase(Locale.ROOT);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
