package io.github.waldas1981.universalhammer.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Common entry point for the Universal Hammer client-model mod. */
public final class UniversalHammerMod implements ModInitializer {
    public static final String MOD_ID = "universalhammer";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        // Paper sends the same channel as a legacy plugin message. Fabric's
        // 26.3 fallback decoder uses this registry entry to decode it.
        PayloadTypeRegistry.clientboundPlay().register(AbilityPayload.TYPE, AbilityPayload.CODEC);
        LOGGER.info("Universal Hammer visual payload registered for Minecraft 26.3");
    }
}
