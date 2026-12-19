package tntdig;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * TNT 世界：
 * 1. 玩家破坏任何方块 → 在原方块位置生成一个点燃的 TNT；
 * 2. 所有生物（烈焰人、末影龙除外）获得苦力怕的跟踪 + 自爆行为。
 */
public class TntDigMod implements ModInitializer {

    public static final String MOD_ID = "tntdig";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        TntDigConfig.load();
        LOGGER.info("[TNT世界] 已加载：破方块生成TNT={}（引信 {} tick）；全员苦力怕={}（探测 {} 格）",
                TntDigConfig.breakTnt.enabled,
                TntDigConfig.breakTnt.fuseTicks,
                TntDigConfig.creeperAll.enabled,
                TntDigConfig.creeperAll.detectRange);
    }
}
