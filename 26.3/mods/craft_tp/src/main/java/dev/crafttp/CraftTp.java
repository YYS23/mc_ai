package dev.crafttp;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CraftTp implements ModInitializer {
    public static final String MOD_ID = "crafttp";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static CraftTpConfig config = CraftTpConfig.load();

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            config = CraftTpConfig.load();
            TeleportManager.reset();
        });

        ServerLifecycleEvents.SERVER_STOPPED.register(server -> config.save());

        ServerTickEvents.END_SERVER_TICK.register(TeleportManager::tick);

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                CraftTpCommand.register(dispatcher));

        LOGGER.info("CraftTP loaded: enabled={}, mode={}, cross={}, lift={}, void={}",
                config.enabled, config.dimensionMode, config.crossDimensionChance,
                config.liftChance, config.netherVoidChance);
    }
}
