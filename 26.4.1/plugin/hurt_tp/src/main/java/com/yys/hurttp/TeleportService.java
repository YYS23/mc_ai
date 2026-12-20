package com.yys.hurttp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class TeleportService {
    private static final Set<Material> DANGEROUS_MATERIALS = EnumSet.of(
            Material.LAVA,
            Material.FIRE,
            Material.SOUL_FIRE,
            Material.MAGMA_BLOCK,
            Material.CACTUS,
            Material.CAMPFIRE,
            Material.SOUL_CAMPFIRE,
            Material.POWDER_SNOW,
            Material.SWEET_BERRY_BUSH,
            Material.WITHER_ROSE
    );

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final EndUnlockManager endUnlockManager;

    private final Set<UUID> pendingTeleports = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Integer> lastTeleportTick = new ConcurrentHashMap<>();
    private final Map<UUID, Long> actionBarTokens = new ConcurrentHashMap<>();

    public TeleportService(JavaPlugin plugin, ConfigManager config, EndUnlockManager endUnlockManager) {
        this.plugin = plugin;
        this.config = config;
        this.endUnlockManager = endUnlockManager;
    }

    public void cleanupPlayer(UUID uuid) {
        pendingTeleports.remove(uuid);
        lastTeleportTick.remove(uuid);
        actionBarTokens.remove(uuid);
    }

    public void shutdown() {
        pendingTeleports.clear();
        lastTeleportTick.clear();
        actionBarTokens.clear();
    }

    public World resolveOverworld() {
        return resolveWorld("overworld", World.Environment.NORMAL);
    }

    public World resolveNether() {
        return resolveWorld("the_nether", World.Environment.NETHER);
    }

    public World resolveEnd() {
        return resolveWorld("the_end", World.Environment.THE_END);
    }

    private World resolveWorld(String minecraftKey, World.Environment environment) {
        NamespacedKey preferred = NamespacedKey.minecraft(minecraftKey);
        for (World world : Bukkit.getWorlds()) {
            if (world.getKey().equals(preferred)) {
                return world;
            }
        }
        for (World world : Bukkit.getWorlds()) {
            if (world.getEnvironment() == environment) {
                return world;
            }
        }
        return null;
    }

    public List<World> getActivePool() {
        List<World> pool = new ArrayList<>(3);
        World overworld = resolveOverworld();
        World nether = resolveNether();
        World end = resolveEnd();
        if (overworld != null) {
            pool.add(overworld);
        }
        if (nether != null) {
            pool.add(nether);
        }
        if (end != null && endUnlockManager.isUnlocked()) {
            pool.add(end);
        }
        return pool;
    }

    public void triggerRandomTeleport(Player player, String causeName) {
        UUID uuid = player.getUniqueId();
        int cooldown = config.getCooldownTicks();
        if (cooldown > 0) {
            Integer last = lastTeleportTick.get(uuid);
            int now = Bukkit.getCurrentTick();
            if (last != null && (now - last) < cooldown) {
                return;
            }
        }

        // Prevent overlapping async chunk generations for the same player while burning/rapidly hit.
        if (!pendingTeleports.add(uuid)) {
            return;
        }

        World current = player.getWorld();
        World targetWorld = chooseDestinationWorld(current);
        if (targetWorld == null) {
            pendingTeleports.remove(uuid);
            return;
        }

        int[] bounds = computeBounds(targetWorld);
        if (config.isDebug()) {
            plugin.getLogger().info("[Debug] Trigger TP for " + player.getName()
                    + " cause=" + causeName
                    + " from=" + current.getKey()
                    + " to=" + targetWorld.getKey()
                    + " bounds=[" + bounds[0] + "," + bounds[1] + ";" + bounds[2] + "," + bounds[3] + "]");
        }

        tryFindAndTeleport(player, uuid, targetWorld, bounds, 0);
    }

    private World chooseDestinationWorld(World current) {
        List<World> pool = getActivePool();
        if (pool.isEmpty()) {
            return current;
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        if (!pool.contains(current)) {
            return pool.get(rng.nextInt(pool.size()));
        }
        List<World> others = new ArrayList<>(pool.size() - 1);
        for (World w : pool) {
            if (!w.equals(current)) {
                others.add(w);
            }
        }
        if (others.isEmpty()) {
            return current;
        }
        if (rng.nextDouble() < config.getOtherDimensionChance()) {
            return others.get(rng.nextInt(others.size()));
        }
        return current;
    }

    private int[] computeBounds(World world) {
        WorldBorder border = world.getWorldBorder();
        double halfSize = border.getSize() / 2.0;
        double maxR = config.getMaxRadius();
        double centerX = border.getCenter().getX();
        double centerZ = border.getCenter().getZ();

        double rawMinX = Math.max(-maxR, centerX - halfSize);
        double rawMaxX = Math.min(maxR, centerX + halfSize);
        double rawMinZ = Math.max(-maxR, centerZ - halfSize);
        double rawMaxZ = Math.min(maxR, centerZ + halfSize);

        int margin = config.getBorderMargin();
        if (rawMaxX - rawMinX > margin * 2.0 + 2.0) {
            rawMinX += margin;
            rawMaxX -= margin;
        }
        if (rawMaxZ - rawMinZ > margin * 2.0 + 2.0) {
            rawMinZ += margin;
            rawMaxZ -= margin;
        }

        int minX = (int) Math.ceil(rawMinX);
        int maxX = (int) Math.floor(rawMaxX);
        int minZ = (int) Math.ceil(rawMinZ);
        int maxZ = (int) Math.floor(rawMaxZ);

        if (minX > maxX) {
            minX = maxX = (int) Math.round(centerX);
        }
        if (minZ > maxZ) {
            minZ = maxZ = (int) Math.round(centerZ);
        }
        return new int[]{minX, maxX, minZ, maxZ};
    }

    private void tryFindAndTeleport(Player player, UUID uuid, World dest, int[] bounds, int attempt) {
        if (!plugin.isEnabled() || !player.isOnline() || player.isDead()) {
            pendingTeleports.remove(uuid);
            return;
        }

        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int centerX = rng.nextInt(bounds[0], bounds[1] + 1);
        int centerZ = rng.nextInt(bounds[2], bounds[3] + 1);
        int chunkX = centerX >> 4;
        int chunkZ = centerZ >> 4;

        dest.getChunkAtAsync(chunkX, chunkZ, true).whenComplete((chunk, throwable) ->
                runOnMainThread(() -> handleLoadedChunk(player, uuid, dest, bounds, attempt, chunkX, chunkZ, centerX, centerZ, chunk, throwable))
        );
    }

    private void handleLoadedChunk(
            Player player,
            UUID uuid,
            World dest,
            int[] bounds,
            int attempt,
            int chunkX,
            int chunkZ,
            int initialX,
            int initialZ,
            Chunk chunk,
            Throwable throwable
    ) {
        if (!plugin.isEnabled() || !player.isOnline() || player.isDead()) {
            pendingTeleports.remove(uuid);
            return;
        }

        if (throwable != null || chunk == null) {
            if (config.isDebug() && throwable != null) {
                plugin.getLogger().warning("[Debug] Chunk load failed at (" + chunkX + "," + chunkZ + "): " + throwable.getMessage());
            }
            if (attempt + 1 < config.getMaxAttempts()) {
                tryFindAndTeleport(player, uuid, dest, bounds, attempt + 1);
            } else {
                pendingTeleports.remove(uuid);
            }
            return;
        }

        int chunkMinX = Math.max(bounds[0], chunkX << 4);
        int chunkMaxX = Math.min(bounds[1], (chunkX << 4) + 15);
        int chunkMinZ = Math.max(bounds[2], chunkZ << 4);
        int chunkMaxZ = Math.min(bounds[3], (chunkZ << 4) + 15);

        int samples = config.getSamplesPerChunk();
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        Location safe = null;

        for (int i = 0; i < samples; i++) {
            int x = (i == 0) ? initialX : rng.nextInt(chunkMinX, chunkMaxX + 1);
            int z = (i == 0) ? initialZ : rng.nextInt(chunkMinZ, chunkMaxZ + 1);
            safe = findSafeSpotInLoadedChunk(dest, x, z);
            if (safe != null) {
                break;
            }
        }

        if (safe == null) {
            if (attempt + 1 < config.getMaxAttempts()) {
                tryFindAndTeleport(player, uuid, dest, bounds, attempt + 1);
                return;
            }
            safe = buildFallbackLocation(dest, chunkX, chunkZ, bounds);
            if (safe == null) {
                pendingTeleports.remove(uuid);
                return;
            }
        }

        boolean highSky = false;
        if (dest.getEnvironment() != World.Environment.NETHER && rng.nextDouble() < config.getHighSkyChance()) {
            highSky = true;
            double newY = safe.getY() + config.getHighSkyOffset();
            if (config.isHighSkyClampMaxHeight()) {
                newY = Math.min(newY, dest.getMaxHeight());
            }
            safe.setY(newY);
        }

        performTeleport(player, uuid, safe, highSky);
    }

    private Location findSafeSpotInLoadedChunk(World world, int x, int z) {
        World.Environment env = world.getEnvironment();
        if (env == World.Environment.NETHER) {
            return findSafeNetherSpot(world, x, z);
        }
        if (env == World.Environment.THE_END) {
            return findSafeEndSpot(world, x, z);
        }
        return findSafeOverworldSpot(world, x, z);
    }

    private Location findSafeOverworldSpot(World world, int x, int z) {
        int y = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING);
        if (y < world.getMinHeight()) {
            return null;
        }
        Block ground = world.getBlockAt(x, y, z);
        Material groundType = ground.getType();
        if (isDangerous(groundType)) {
            return null;
        }
        boolean validGround = (groundType == Material.WATER && config.isAllowWater())
                || (ground.isSolid() && !ground.isLiquid());
        if (!validGround) {
            return null;
        }
        if (!isSafeBodySpace(world.getBlockAt(x, y + 1, z)) || !isSafeBodySpace(world.getBlockAt(x, y + 2, z))) {
            return null;
        }
        return new Location(world, x + 0.5, y + 1.0, z + 0.5);
    }

    private Location findSafeEndSpot(World world, int x, int z) {
        int y = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING);
        if (y < world.getMinHeight()) {
            return null;
        }
        Block ground = world.getBlockAt(x, y, z);
        if (ground.isEmpty() || !ground.isSolid() || ground.isLiquid() || isDangerous(ground.getType())) {
            return null;
        }
        if (!isSafeBodySpace(world.getBlockAt(x, y + 1, z)) || !isSafeBodySpace(world.getBlockAt(x, y + 2, z))) {
            return null;
        }
        return new Location(world, x + 0.5, y + 1.0, z + 0.5);
    }

    private Location findSafeNetherSpot(World world, int x, int z) {
        int minY = Math.max(world.getMinHeight() + 1, config.getNetherMinY());
        int maxY = Math.min(world.getMaxHeight() - 3, config.getNetherMaxY());
        if (minY > maxY) {
            return null;
        }

        List<Integer> candidates = new ArrayList<>();
        for (int y = minY; y <= maxY; y++) {
            Block ground = world.getBlockAt(x, y, z);
            Material gType = ground.getType();
            if (!ground.isSolid() || gType == Material.BEDROCK || isDangerous(gType)) {
                continue;
            }
            if (isSafeBodySpace(world.getBlockAt(x, y + 1, z)) && isSafeBodySpace(world.getBlockAt(x, y + 2, z))) {
                candidates.add(y);
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }
        int chosenY = candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
        return new Location(world, x + 0.5, chosenY + 1.0, z + 0.5);
    }

    private Location buildFallbackLocation(World world, int chunkX, int chunkZ, int[] bounds) {
        World.Environment env = world.getEnvironment();
        if (env == World.Environment.THE_END && !config.isEndFallbackPlatformEnabled()) {
            return null;
        }

        // Keep the 3x3 platform strictly inside the already-loaded chunk to avoid sync chunk loads.
        int baseX = clamp((chunkX << 4) + 8, Math.max(bounds[0], (chunkX << 4) + 1), Math.min(bounds[1], (chunkX << 4) + 14));
        int baseZ = clamp((chunkZ << 4) + 8, Math.max(bounds[2], (chunkZ << 4) + 1), Math.min(bounds[3], (chunkZ << 4) + 14));

        int platformY;
        if (env == World.Environment.NETHER) {
            platformY = clamp(64, Math.max(world.getMinHeight() + 2, config.getNetherMinY()), Math.min(world.getMaxHeight() - 4, config.getNetherMaxY()));
        } else if (env == World.Environment.THE_END) {
            platformY = clamp(config.getEndFallbackPlatformY(), world.getMinHeight() + 2, world.getMaxHeight() - 4);
        } else {
            int highest = world.getHighestBlockYAt(baseX, baseZ, HeightMap.MOTION_BLOCKING);
            platformY = clamp(Math.max(highest, 64), world.getMinHeight() + 2, world.getMaxHeight() - 4);
        }

        Material mat = config.getEndFallbackPlatformMaterial();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                world.getBlockAt(baseX + dx, platformY, baseZ + dz).setType(mat, false);
                for (int dy = 1; dy <= 3; dy++) {
                    world.getBlockAt(baseX + dx, platformY + dy, baseZ + dz).setType(Material.AIR, false);
                }
            }
        }
        return new Location(world, baseX + 0.5, platformY + 1.0, baseZ + 0.5);
    }

    private void performTeleport(Player player, UUID uuid, Location target, boolean highSky) {
        if (!plugin.isEnabled() || !player.isOnline() || player.isDead()) {
            pendingTeleports.remove(uuid);
            return;
        }

        Location currentLoc = player.getLocation();
        target.setYaw(currentLoc.getYaw());
        target.setPitch(currentLoc.getPitch());

        if (player.isInsideVehicle()) {
            player.leaveVehicle();
        }
        if (config.isResetFallDistance()) {
            player.setFallDistance(0f);
        }

        player.teleportAsync(target, PlayerTeleportEvent.TeleportCause.PLUGIN).whenComplete((success, err) ->
                runOnMainThread(() -> {
                    pendingTeleports.remove(uuid);
                    if (err != null || !Boolean.TRUE.equals(success) || !player.isOnline()) {
                        if (config.isDebug() && err != null) {
                            plugin.getLogger().warning("[Debug] teleportAsync failed for " + player.getName() + ": " + err.getMessage());
                        }
                        return;
                    }
                    if (config.getCooldownTicks() > 0) {
                        lastTeleportTick.put(uuid, Bukkit.getCurrentTick());
                    }
                    if (config.isResetFallDistance()) {
                        player.setFallDistance(0f);
                    }
                    if (config.isActionBarEnabled()) {
                        showCoordinateActionBar(player, target);
                    }
                    if (config.isDebug()) {
                        plugin.getLogger().info("[Debug] Teleported " + player.getName()
                                + " -> " + target.getWorld().getKey()
                                + " (" + target.getBlockX() + ", " + target.getBlockY() + ", " + target.getBlockZ() + ")"
                                + (highSky ? " [HIGH_SKY]" : ""));
                    }
                })
        );
    }

    private void showCoordinateActionBar(Player player, Location target) {
        UUID uuid = player.getUniqueId();
        World world = target.getWorld();
        String dimName = config.getDimensionDisplayName(world);
        String formatted = config.getActionBarFormat()
                .replace("{dimension}", dimName)
                .replace("{world}", world.getName())
                .replace("{x}", String.valueOf(target.getBlockX()))
                .replace("{y}", String.valueOf(target.getBlockY()))
                .replace("{z}", String.valueOf(target.getBlockZ()));

        Component component = LegacyComponentSerializer.legacySection().deserialize(formatted);
        long token = actionBarTokens.merge(uuid, 1L, Long::sum);
        player.sendActionBar(component);

        int duration = config.getActionBarDurationTicks();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!plugin.isEnabled() || !player.isOnline()) {
                return;
            }
            if (Objects.equals(actionBarTokens.get(uuid), token)) {
                player.sendActionBar(Component.empty());
            }
        }, duration);
    }

    private boolean isSafeBodySpace(Block block) {
        return block.isPassable() && !block.isLiquid() && !isDangerous(block.getType());
    }

    private boolean isDangerous(Material material) {
        return DANGEROUS_MATERIALS.contains(material);
    }

    private void runOnMainThread(Runnable task) {
        if (!plugin.isEnabled()) {
            return;
        }
        if (Bukkit.isPrimaryThread()) {
            task.run();
        } else {
            plugin.getServer().getScheduler().runTask(plugin, task);
        }
    }

    private static int clamp(int value, int min, int max) {
        if (min > max) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }
}
