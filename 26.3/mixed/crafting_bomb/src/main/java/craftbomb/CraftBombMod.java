package craftbomb;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 工作台炸弹 —— 打开工作台界面超过设定时间，就以工作台为中心爆炸（威力等同闪电苦力怕）。
 */
public class CraftBombMod implements ModInitializer {

    public static final String MOD_ID = "craftbomb";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        CraftBombConfig.load();
        LOGGER.info("[工作台炸弹] 已加载：计时 {} 秒（{} tick），威力 {}，火焰 {}", CraftBombConfig.delaySeconds,
                CraftBombConfig.delayTicks(), CraftBombConfig.power, CraftBombConfig.fire);
    }
}
