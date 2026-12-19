package craftbomb.paper;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * 工作台炸弹 · Paper 版。
 * 只对 names 名单里的玩家生效：打开工作台界面超时，就以玩家身体中心爆炸。
 */
public final class CraftBombPaper extends JavaPlugin {

    private CraftBombSettings settings;
    private CraftBombListener listener;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        settings = new CraftBombSettings(this);
        settings.load();

        listener = new CraftBombListener(this, settings);
        getServer().getPluginManager().registerEvents(listener, this);
        listener.start();

        CraftBombCommand command = new CraftBombCommand(this, settings, listener);
        PluginCommand pluginCommand = getCommand("craftbomb");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        }

        getLogger().info("已启用：计时 " + settings.delaySeconds + " 秒，威力 " + settings.power
                + "，冷却 " + settings.cooldownSeconds + " 秒，生效玩家 " + settings.describePlayers());
    }

    @Override
    public void onDisable() {
        if (listener != null) {
            listener.stop();
        }
    }

    /** /craftbomb reload：重读 config.yml，并把计时状态清零 */
    public void reloadSettings() {
        settings.load();
        if (listener != null) {
            listener.resetAll();
        }
    }
}
