package tntdig;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;

/**
 * 需求 2：给每一个 Mob 的 GoalSelector 懒安装苦力怕行为。
 *
 * 不逐个改写各生物类，由 Mob#tick 头部调用 install；
 * 同一个 Mob 只安装一次。
 */
public final class CreeperBehavior {

    private CreeperBehavior() {
    }

    /**
     * @return true 表示该 Mob 已处理完毕（已安装，或被排除）
     */
    public static boolean install(Mob mob) {
        if (isExcluded(mob)) return true;

        GoalSelector selector = mob.getGoalSelector();
        for (WrappedGoal wrapped : selector.getAvailableGoals()) {
            if (wrapped.getGoal() instanceof CreeperBehaviorGoal) {
                return true;
            }
        }
        selector.addGoal(0, new CreeperBehaviorGoal(mob));
        return true;
    }

    public static boolean isExcluded(Mob mob) {
        // 苦力怕本身已有原版行为，避免叠加
        if (mob instanceof Creeper) return true;
        // 需求明确排除
        if (mob instanceof Blaze) return true;
        if (mob instanceof EnderDragon) return true;

        String id = EntityType.getKey(mob.getType()).toString();
        for (String excluded : TntDigConfig.creeperAll.excludedEntities) {
            if (excluded != null && excluded.equalsIgnoreCase(id)) {
                return true;
            }
        }
        return false;
    }
}
