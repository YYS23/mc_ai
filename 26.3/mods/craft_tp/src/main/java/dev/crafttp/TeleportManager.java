package dev.crafttp;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * 排队、冷却与真正执行传送。
 */
public final class TeleportManager {
    private static final Map<UUID, Integer> PENDING = new HashMap<>();
    private static final Map<UUID, Long> COOLDOWN_UNTIL = new HashMap<>();

    private TeleportManager() {
    }

    public static void reset() {
        PENDING.clear();
        COOLDOWN_UNTIL.clear();
    }

    /** 合成结果槽被取走后调用（服务端） */
    public static void onCrafted(ServerPlayer player) {
        CraftTpConfig cfg = CraftTp.config;
        if (!cfg.enabled || player.isSpectator()) {
            return;
        }
        UUID id = player.getUUID();
        if (PENDING.containsKey(id)) {
            return;
        }

        long now = ticks(player);
        Long until = COOLDOWN_UNTIL.get(id);
        if (until != null && now < until) {
            return;
        }

        PENDING.put(id, Math.max(0, cfg.teleportDelayTicks));
    }

    public static void tick(MinecraftServer server) {
        if (PENDING.isEmpty()) {
            return;
        }
        if (!CraftTp.config.enabled) {
            PENDING.clear();
            return;
        }
        Iterator<Map.Entry<UUID, Integer>> iterator = PENDING.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Integer> entry = iterator.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null || player.isRemoved()) {
                iterator.remove();
                continue;
            }
            int remaining = entry.getValue() - 1;
            if (remaining > 0) {
                entry.setValue(remaining);
                continue;
            }
            iterator.remove();
            execute(player);
        }
    }

    /** 立即执行一次传送（/crafttp test 用） */
    public static void force(ServerPlayer player) {
        PENDING.remove(player.getUUID());
        COOLDOWN_UNTIL.remove(player.getUUID());
        execute(player);
    }

    private static void execute(ServerPlayer player) {
        CraftTpConfig cfg = CraftTp.config;
        TeleportPlanner.Plan plan = TeleportPlanner.plan(player, cfg);

        ServerLevel target = player.level().getServer().getLevel(plan.dimension());
        if (target == null) {
            return;
        }

        Vec3 destination = new Vec3(plan.x(), plan.y(), plan.z());
        TeleportTransition transition = new TeleportTransition(target, destination, Vec3.ZERO,
                player.getYRot(), player.getXRot(), TeleportTransition.DO_NOTHING);
        player.teleport(transition);
        player.resetFallDistance();
        player.setDeltaMovement(Vec3.ZERO);

        COOLDOWN_UNTIL.put(player.getUUID(), ticks(player) + Math.max(0, cfg.cooldownTicks));

        if (cfg.effects) {
            target.playSound(null, destination.x, destination.y, destination.z,
                    SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
            target.sendParticles(ParticleTypes.PORTAL, destination.x, destination.y + 1.0, destination.z,
                    32, 0.5, 1.0, 0.5, 0.15);
        }

        if (plan.voidDeath()) {
            player.sendOverlayMessage(Component.translatable("crafttp.msg.void"));
        } else {
            player.sendOverlayMessage(Component.translatable("crafttp.msg.arrived",
                    Component.translatable(dimensionKey(plan.dimension())),
                    (int) plan.x(), (int) plan.y(), (int) plan.z()));
        }
    }

    private static long ticks(ServerPlayer player) {
        return player.level().getServer().getTickCount();
    }

    private static String dimensionKey(ResourceKey<Level> key) {
        if (key.equals(Level.NETHER)) {
            return "crafttp.dim.the_nether";
        }
        if (key.equals(Level.END)) {
            return "crafttp.dim.the_end";
        }
        return "crafttp.dim.overworld";
    }
}
