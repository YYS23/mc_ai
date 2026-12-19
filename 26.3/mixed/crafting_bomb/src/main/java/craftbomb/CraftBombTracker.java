package craftbomb;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 计时与爆炸。只在服务端线程执行。
 */
public final class CraftBombTracker {

    private static final Map<UUID, PlayerState> STATES = new HashMap<>();
    private static final Map<UUID, TableRef> LAST_TABLE = new HashMap<>();

    private CraftBombTracker() {
    }

    /** 由 CraftingTableBlock#useWithoutItem 调用：玩家右键工作台时记下坐标 */
    public static void recordTable(ServerPlayer player, BlockPos pos, ResourceKey<Level> dimension) {
        LAST_TABLE.put(player.getUUID(), new TableRef(pos.immutable(), dimension));
    }

    /** 每个服务端 tick 调用一次 */
    public static void tick(MinecraftServer server) {
        if (!CraftBombConfig.enabled) {
            STATES.clear();
            return;
        }
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        for (ServerPlayer player : players) {
            PlayerState state = STATES.computeIfAbsent(player.getUUID(), id -> new PlayerState());

            if (state.cooldownTicks > 0) {
                state.cooldownTicks--;
                state.openTicks = 0;
                continue;
            }

            // 工作台界面在服务端表现为 CraftingMenu；关闭后立刻变回背包菜单
            if (player.containerMenu instanceof CraftingMenu) {
                if (state.openTicks == 0) {
                    state.resolveTarget(player);
                }
                state.openTicks++;
                if (state.openTicks >= CraftBombConfig.delayTicks()) {
                    detonate(player, state);
                }
            } else {
                state.openTicks = 0;
            }
        }
        STATES.keySet().removeIf(id -> players.stream().noneMatch(p -> p.getUUID().equals(id)));
    }

    private static void detonate(ServerPlayer player, PlayerState state) {
        state.openTicks = 0;
        state.cooldownTicks = CraftBombConfig.cooldownTicks();

        ServerLevel level = player.level();

        // 爆心放在玩家身体中心（脚底 + 半个身高），而不是工作台方块正中。
        // 方块正中的中心埋在坚固方块内部，ServerExplosion 的 getSeenPercent 射线会被方块挡住，
        // 可见度趋近 0，伤害只剩一点点（方块本体却照样被炸掉）。
        Vec3 center = player.position().add(0.0D, player.getBbHeight() * 0.5D, 0.0D);
        double x = center.x;
        double y = center.y;
        double z = center.z;

        // 先关界面，避免玩家在爆炸瞬间继续操作工作台
        player.closeContainer();

        // 与闪电苦力怕一致：威力 6.0、无火、MOB 破坏类型。
        // source 必须传 null：ServerExplosion 用 ServerLevel#getEntities(source, aabb) 收集目标，
        // 传玩家会把这个玩家自己从候选里剔除，导致“炸了但自己没有伤害”。
        // 传 null 后伤害来源不带实体，创造/旁观的无敌判断照常生效，不会强制扣血。
        level.explode(null, x, y, z, CraftBombConfig.power, CraftBombConfig.fire, Level.ExplosionInteraction.MOB);
    }

    private record TableRef(BlockPos pos, ResourceKey<Level> dimension) {
    }

    private static final class PlayerState {
        int openTicks;
        int cooldownTicks;
        BlockPos pos;
        ResourceKey<Level> dimension;

        void resolveTarget(ServerPlayer player) {
            ResourceKey<Level> current = player.level().dimension();
            TableRef ref = LAST_TABLE.get(player.getUUID());
            dimension = current;
            pos = (ref != null && ref.dimension().equals(current))
                    ? ref.pos()
                    : player.blockPosition().immutable();
        }
    }
}

