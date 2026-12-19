package dev.crafttp;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;

/**
 * 负责决定"这一次传送去哪"：维度、坐标、落点。
 */
public final class TeleportPlanner {
    public record Plan(ResourceKey<Level> dimension, double x, double y, double z, boolean voidDeath) {
    }

    private static final List<ResourceKey<Level>> TWO_DIMENSIONS = List.of(Level.OVERWORLD, Level.NETHER);
    private static final List<ResourceKey<Level>> THREE_DIMENSIONS = List.of(Level.OVERWORLD, Level.NETHER, Level.END);

    private TeleportPlanner() {
    }

    public static Plan plan(ServerPlayer player, CraftTpConfig cfg) {
        ServerLevel level = player.level();
        RandomSource random = level.getRandom();

        if (random.nextDouble() < cfg.liftChance) {
            return lift(player, cfg, level);
        }
        return randomTeleport(player, cfg, level, random);
    }

    /** 10% 分支：原地升空，X/Z 与维度都不变 */
    private static Plan lift(ServerPlayer player, CraftTpConfig cfg, ServerLevel level) {
        int minY = level.getMinY() + 2;
        int maxY = level.getMaxY() - 2;
        if (level.dimension().equals(Level.NETHER)) {
            // 下界基岩顶大约在 128，超过就会被困在屋顶上
            maxY = Math.min(maxY, 120);
        }
        int y = (int) Math.floor(player.getY()) + cfg.liftHeight;
        y = Math.max(minY, Math.min(maxY, y));
        return new Plan(level.dimension(), player.getX(), y, player.getZ(), false);
    }

    private static Plan randomTeleport(ServerPlayer player, CraftTpConfig cfg, ServerLevel current, RandomSource random) {
        ResourceKey<Level> currentKey = current.dimension();
        List<ResourceKey<Level>> pool = cfg.dimensionMode == CraftTpConfig.DimensionMode.THREE
                ? THREE_DIMENSIONS : TWO_DIMENSIONS;

        ResourceKey<Level> targetKey = currentKey;
        if (pool.contains(currentKey) && random.nextDouble() < cfg.crossDimensionChance) {
            List<ResourceKey<Level>> others = new ArrayList<>(pool);
            others.remove(currentKey);
            targetKey = others.get(random.nextInt(others.size()));
        }

        ServerLevel target = current.getServer().getLevel(targetKey);
        if (target == null) {
            target = current;
            targetKey = currentKey;
        }

        int x = randomX(target, targetKey, random, cfg);
        int z = randomZ(target, targetKey, random, cfg);

        if (targetKey.equals(Level.NETHER) && random.nextDouble() < cfg.netherVoidChance) {
            // 下界没有天然虚空，直接丢到世界底部以下强制坠落
            return new Plan(targetKey, x + 0.5, target.getMinY() - 72.0, z + 0.5, true);
        }

        BlockPos landing = findLanding(target, targetKey, x, z, random, cfg);
        if (landing == null) {
            landing = fallback(target, targetKey);
        }
        return new Plan(targetKey, landing.getX() + 0.5, landing.getY(), landing.getZ() + 0.5, false);
    }

    private static int randomX(ServerLevel level, ResourceKey<Level> key, RandomSource random, CraftTpConfig cfg) {
        WorldBorder border = level.getWorldBorder();
        if (key.equals(Level.END)) {
            double radius = endRadius(level, cfg);
            return (int) Math.round(border.getCenterX() + (random.nextDouble() * 2.0 - 1.0) * radius);
        }
        double span = Math.max(64.0, border.getSize() / 2.0 - 32.0);
        return (int) Math.round(border.getCenterX() + (random.nextDouble() * 2.0 - 1.0) * span);
    }

    private static int randomZ(ServerLevel level, ResourceKey<Level> key, RandomSource random, CraftTpConfig cfg) {
        WorldBorder border = level.getWorldBorder();
        if (key.equals(Level.END)) {
            double radius = endRadius(level, cfg);
            return (int) Math.round(border.getCenterZ() + (random.nextDouble() * 2.0 - 1.0) * radius);
        }
        double span = Math.max(64.0, border.getSize() / 2.0 - 32.0);
        return (int) Math.round(border.getCenterZ() + (random.nextDouble() * 2.0 - 1.0) * span);
    }

    /** 末地采样半径：配置值与世界边界取较小者 */
    private static double endRadius(ServerLevel level, CraftTpConfig cfg) {
        WorldBorder border = level.getWorldBorder();
        return Math.max(256.0, Math.min(cfg.endSearchRadius, border.getSize() / 2.0 - 32.0));
    }

    private static BlockPos findLanding(ServerLevel level, ResourceKey<Level> key, int startX, int startZ,
                                        RandomSource random, CraftTpConfig cfg) {
        boolean end = key.equals(Level.END);
        boolean nether = key.equals(Level.NETHER);
        int attempts = end ? cfg.endMaxAttempts : cfg.safeSearchAttempts;

        for (int attempt = 0; attempt < attempts; attempt++) {
            int x = startX;
            int z = startZ;
            if (attempt > 0) {
                if (end) {
                    // 末地：每次重新在岛屿带里取样，避免一直贴着同一个虚空点
                    WorldBorder border = level.getWorldBorder();
                    double radius = endRadius(level, cfg);
                    x = (int) Math.round(border.getCenterX() + (random.nextDouble() * 2.0 - 1.0) * radius);
                    z = (int) Math.round(border.getCenterZ() + (random.nextDouble() * 2.0 - 1.0) * radius);
                } else {
                    x = startX + random.nextInt(33) - 16;
                    z = startZ + random.nextInt(33) - 16;
                }
            }

            level.getChunk(x >> 4, z >> 4);
            BlockPos spot = nether ? netherSpot(level, x, z) : surfaceSpot(level, x, z);
            if (spot != null) {
                return spot;
            }
        }
        return null;
    }

    /** 主世界 / 末地：找地表落脚点，虚空返回 null */
    private static BlockPos surfaceSpot(ServerLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        if (y <= level.getMinY() + 1) {
            return null;
        }
        BlockPos pos = new BlockPos(x, y, z);
        BlockState below = level.getBlockState(pos.below());
        if (below.isAir() || isHazard(below)) {
            return null;
        }
        BlockState at = level.getBlockState(pos);
        if (!at.isAir() && at.getFluidState().isEmpty()) {
            return null;
        }
        return pos;
    }

    /** 下界：从屋顶下方往下扫，找 2 格空气 + 实心地面 */
    private static BlockPos netherSpot(ServerLevel level, int x, int z) {
        int top = Math.min(level.getMaxY() - 3, 120);
        int bottom = Math.max(level.getMinY() + 2, 28);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = top; y >= bottom; y--) {
            pos.set(x, y, z);
            if (isSafeStanding(level, pos)) {
                return pos.immutable();
            }
        }
        return null;
    }

    private static boolean isSafeStanding(ServerLevel level, BlockPos pos) {
        BlockState at = level.getBlockState(pos);
        BlockState above = level.getBlockState(pos.above());
        if (!at.isAir() || !above.isAir()) {
            return false;
        }
        BlockState floor = level.getBlockState(pos.below());
        if (floor.isAir() || !floor.getFluidState().isEmpty()) {
            return false;
        }
        return !isHazard(floor);
    }

    private static boolean isHazard(BlockState state) {
        return state.is(Blocks.LAVA)
                || state.is(Blocks.FIRE)
                || state.is(Blocks.SOUL_FIRE)
                || state.is(Blocks.MAGMA_BLOCK)
                || state.is(Blocks.CACTUS)
                || state.is(Blocks.POWDER_SNOW)
                || state.is(Blocks.SWEET_BERRY_BUSH);
    }

    private static BlockPos fallback(ServerLevel level, ResourceKey<Level> key) {
        if (key.equals(Level.END)) {
            return ServerLevel.END_SPAWN_POINT;
        }
        if (level.getRespawnData().dimension().equals(key)) {
            return level.getRespawnData().pos();
        }
        if (key.equals(Level.NETHER)) {
            BlockPos spot = netherSpotNear(level, 0, 0);
            if (spot != null) {
                return spot;
            }
            return new BlockPos(0, 64, 0);
        }
        level.getChunk(0, 0);
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0);
        return new BlockPos(0, Math.max(level.getMinY() + 2, y), 0);
    }

    /** 下界兜底：以原点为中心小范围找洞穴，避免直接塞进岩层 */
    private static BlockPos netherSpotNear(ServerLevel level, int originX, int originZ) {
        BlockPos center = netherSpot(level, originX, originZ);
        if (center != null) {
            return center;
        }
        for (int radius = 16; radius <= 64; radius += 16) {
            for (int i = 0; i < 4; i++) {
                int x = originX + (int) Math.round(Math.cos(i * Math.PI / 2.0) * radius);
                int z = originZ + (int) Math.round(Math.sin(i * Math.PI / 2.0) * radius);
                level.getChunk(x >> 4, z >> 4);
                BlockPos spot = netherSpot(level, x, z);
                if (spot != null) {
                    return spot;
                }
            }
        }
        return null;
    }
}
