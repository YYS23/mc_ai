package speedboost;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 全体加速 —— 给所有生物（玩家、怪物、动物、村民等）的移动速度挂一个属性修饰符。
 * 默认 +20%（0.2，等同药水「速度 I」），不占药水效果栏，也不会被牛奶解除。
 */
public class SpeedBoostMod implements ModInitializer {

    public static final String MOD_ID = "speedboost";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        SpeedBoostConfig.load();
        LOGGER.info("[全体加速] 已加载：移动速度 +{}（{}%），启用 {}", SpeedBoostConfig.speedBonus,
                Math.round(SpeedBoostConfig.speedBonus * 100.0D), SpeedBoostConfig.enabled);
    }
}
