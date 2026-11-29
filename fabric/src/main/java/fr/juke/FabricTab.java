package fr.juke;

import fr.juke.config.Config;
import fr.juke.util.TablistVariables;
import fr.juke.util.TextFormatter;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundTabListPacket;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fabric entrypoint. The tab list is pushed from the server tick, so the same class is what a
 * singleplayer world runs as well: this mod ships {@code "environment": "*"}.
 */
public class FabricTab implements ModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger(FabricTab.class);

    private static int updateTimer;

    @Override
    public void onInitialize() {
        Config.INSTANCE.load();

        ServerTickEvents.END_SERVER_TICK.register(FabricTab::onServerTick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (!Config.INSTANCE.enabled) {
                return;
            }

            String motd = Config.INSTANCE.motd;
            if (motd != null && !motd.isEmpty()) {
                handler.player.sendSystemMessage(Component.literal(motd));
            }
        });

        LOGGER.info("Loaded fabric-tab");
    }

    private static void onServerTick(MinecraftServer server) {
        TablistVariables.onTick(server);

        if (!Config.INSTANCE.enabled) {
            return;
        }

        int interval = Config.INSTANCE.refreshTickInterval <= 0
                ? 20
                : Config.INSTANCE.refreshTickInterval;

        if (++updateTimer < interval) {
            return;
        }
        updateTimer = 0;

        server.getPlayerList().broadcastAll(new ClientboundTabListPacket(
                Component.literal(TextFormatter.tablistChars(orEmpty(Config.INSTANCE.header))),
                Component.literal(TextFormatter.tablistChars(orEmpty(Config.INSTANCE.footer)))));
    }

    private static String orEmpty(String value) {
        return value == null ? "" : value;
    }
}
