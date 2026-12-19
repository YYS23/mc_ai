package groundfriction;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 地面摩擦 —— 把所有方块的地面摩擦统一改成设定值，对玩家、生物、掉落物一致生效。
 * 数值越大越滑（原版地面 0.6、冰 0.98），默认 0.999 表示几乎不减速。
 */
public class GroundFrictionMod implements ModInitializer {

    public static final String MOD_ID = "groundfriction";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        GroundFrictionConfig.load();
        LOGGER.info("[地面摩擦] 已加载：摩擦 {}（原版地面 0.6 / 冰 0.98），启用 {}",
                GroundFrictionConfig.friction, GroundFrictionConfig.enabled);
    }
}
