package tntdig;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;

import java.util.EnumSet;

/**
 * 苦力怕行为：
 * - 持续追踪同维度最近的玩家；
 * - 距离进入 triggerRange、且能看到玩家时停下、播放嘶嘶声、冒烟；
 * - fuseTicks 后按苦力怕的方式爆炸（威力 3、遵循 mobGriefing），随后消失。
 */
public class CreeperBehaviorGoal extends Goal {

    private final Mob mob;
    private ServerPlayer target;
    private int swellTicks;
    private boolean swelling;
    private int repathCooldown;

    public CreeperBehaviorGoal(Mob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        TntDigConfig.CreeperAll cfg = TntDigConfig.creeperAll;
        if (!cfg.enabled) return false;
        if (mob.isNoAi() || !mob.isAlive() || mob.isRemoved()) return false;
        if (!(mob.level() instanceof ServerLevel level)) return false;
        if (mob.getNavigation() == null) return false;

        this.target = findNearestPlayer(level, cfg);
        return this.target != null;
    }

    @Override
    public boolean canContinueToUse() {
        TntDigConfig.CreeperAll cfg = TntDigConfig.creeperAll;
        if (!cfg.enabled) return false;
        if (target == null || target.isRemoved() || !target.isAlive() || target.isSpectator()) return false;
        if (!cfg.trackCreativePlayers && target.isCreative()) return false;
        if (!mob.isAlive() || mob.isRemoved()) return false;
        if (!(mob.level() instanceof ServerLevel)) return false;

        // 留一点余量，避免在探测边缘反复启停
        double limit = cfg.detectRange + 8.0D;
        return mob.distanceToSqr(target) <= limit * limit;
    }

    @Override
    public void start() {
        this.swellTicks = 0;
        this.swelling = false;
        this.repathCooldown = 0;
    }

    @Override
    public void stop() {
        this.target = null;
        this.swelling = false;
        this.swellTicks = 0;
        mob.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (!(mob.level() instanceof ServerLevel level)) return;
        TntDigConfig.CreeperAll cfg = TntDigConfig.creeperAll;
        if (target == null) return;

        mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
        double distSq = mob.distanceToSqr(target);

        if (swelling) {
            boolean lostSight = !mob.getSensing().hasLineOfSight(target);
            if (distSq > cfg.escapeRange * cfg.escapeRange || lostSight) {
                // 玩家拉开或躲到掩体后，取消引信
                swelling = false;
                swellTicks = 0;
            } else {
                mob.getNavigation().stop();
                swellTicks++;

                if (swellTicks % 3 == 0) {
                    level.sendParticles(ParticleTypes.LARGE_SMOKE,
                            mob.getX(), mob.getY() + mob.getBbHeight() * 0.5D, mob.getZ(),
                            3, 0.2D, 0.2D, 0.2D, 0.01D);
                }

                if (swellTicks >= cfg.fuseTicks) {
                    explode(level, cfg);
                }
                return;
            }
        }

        // 进入引爆距离且能看到玩家 → 开始引信
        if (distSq <= cfg.triggerRange * cfg.triggerRange && mob.getSensing().hasLineOfSight(target)) {
            swelling = true;
            swellTicks = 0;
            mob.getNavigation().stop();
            level.playSound(null, mob.getX(), mob.getY(), mob.getZ(),
                    SoundEvents.CREEPER_PRIMED, mob.getSoundSource(), 1.0F, 0.5F);
            return;
        }

        // 追踪玩家；每 10 tick 重新寻路一次
        if (repathCooldown > 0) {
            repathCooldown--;
        } else {
            repathCooldown = 10;
            mob.getNavigation().moveTo(target, cfg.chaseSpeed);
        }
    }

    private void explode(ServerLevel level, TntDigConfig.CreeperAll cfg) {
        level.explode(mob, mob.getX(), mob.getY(), mob.getZ(),
                (float) cfg.explosionPower, Level.ExplosionInteraction.MOB);
        mob.discard();
    }

    private ServerPlayer findNearestPlayer(ServerLevel level, TntDigConfig.CreeperAll cfg) {
        ServerPlayer best = null;
        double bestDist = Double.MAX_VALUE;
        double rangeSq = cfg.detectRange * cfg.detectRange;

        for (ServerPlayer player : level.players()) {
            if (player.isRemoved() || !player.isAlive() || player.isSpectator()) continue;
            if (!cfg.trackCreativePlayers && player.isCreative()) continue;

            double dist = mob.distanceToSqr(player);
            if (dist <= rangeSq && dist < bestDist) {
                bestDist = dist;
                best = player;
            }
        }
        return best;
    }
}
