package fr.eriniumgroup.skyzer.messenger;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.messenger.command.MessengerCommands;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** Branchement des Messagers : simulation toutes les {@code stepIntervalTicks}, commandes. */
public final class MessengerSetup {

    private MessengerSetup() {}

    public static void init(IEventBus modBus) {
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> MessengerCommands.register(e.getDispatcher()));
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent e) -> {
            if (e.phase != TickEvent.Phase.END || !MessengerConfig.enabled()) {
                return;
            }
            MinecraftServer server = e.getServer();
            if (server.getTickCount() % MessengerConfig.stepIntervalTicks() != 0) {
                return;
            }
            try {
                MessengerService.get(server).step(server, server.overworld().getGameTime());
            } catch (RuntimeException ex) {
                SkyzerBeyond.LOGGER.error("[skyzer_beyond] simulation des Messagers en échec", ex);
            }
        });
    }
}
