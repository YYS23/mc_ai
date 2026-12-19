package craftbomb.paper;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 每秒 20 次的计时器。只在服务端主线程跑，和原模组的 tickServer 逻辑一致。
 */
public final class CraftBombListener implements Listener {

    private final JavaPlugin plugin;
    private final CraftBombSettings settings;
    private final Map<UUID, PlayerState> states = new HashMap<>();
    private BukkitTask task;

    public CraftBombListener(JavaPlugin plugin, CraftBombSettings settings) {
        this.plugin = plugin;
        this.settings = settings;
    }

    public void start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        states.clear();
    }

    public void resetAll() {
        states.clear();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        states.remove(event.getPlayer().getUniqueId());
    }

    private void tick() {
        if (!settings.enabled) {
            states.clear();
            return;
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!settings.isTarget(player)) {
                states.remove(player.getUniqueId());
                continue;
            }

            PlayerState state = states.computeIfAbsent(player.getUniqueId(), id -> new PlayerState());

            if (state.cooldownTicks > 0) {
                state.cooldownTicks--;
                state.openTicks = 0;
                continue;
            }

            // 工作台界面在服务端表现为 WORKBENCH 类型的 InventoryView
            if (player.getOpenInventory().getType() == InventoryType.WORKBENCH) {
                state.openTicks++;
                if (state.openTicks >= settings.delayTicks()) {
                    detonate(player, state);
                }
            } else {
                state.openTicks = 0;
            }
        }

        states.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
    }

    private void detonate(Player player, PlayerState state) {
        state.openTicks = 0;
        state.cooldownTicks = settings.cooldownTicks();

        // 先关界面，避免爆炸瞬间还能继续操作工作台
        player.closeInventory();

        // 爆心取玩家身体中心：方块正中的中心埋在方块内部，可见度射线会被挡住，伤害只剩个位数
        Location center = player.getLocation().clone()
                .add(0.0D, player.getBoundingBox().getHeight() / 2.0D, 0.0D);

        player.getWorld().createExplosion(center, settings.power, settings.fire, true);

        plugin.getLogger().info("玩家 " + player.getName() + " 打开工作台超时，已在 "
                + String.format(Locale.ROOT, "%.1f, %.1f, %.1f", center.getX(), center.getY(), center.getZ())
                + " 触发爆炸");
    }

    private static final class PlayerState {
        int openTicks;
        int cooldownTicks;
    }
}
