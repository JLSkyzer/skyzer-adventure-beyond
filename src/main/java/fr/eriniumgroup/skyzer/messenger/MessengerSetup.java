package fr.eriniumgroup.skyzer.messenger;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.messenger.command.MessengerCommands;
import fr.eriniumgroup.skyzer.messenger.terminal.TerminalHandlers;
import fr.eriniumgroup.skyzer.messenger.terminal.TerminalMenu;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkDataEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** Branchement des Messagers : simulation toutes les {@code stepIntervalTicks}, commandes. */
public final class MessengerSetup {

    private MessengerSetup() {}

    /** Écrans web des terminaux (aussi appelé par les tests) : mêmes textes que le Comptoir, plus ceux des Messagers. */
    public static void declareScreens() {
        WebScreens.declare("terminal_commande", "skyzer_beyond.shop.ui.", "skyzer_beyond.messenger.terminal.",
                "skyzer_beyond.messenger.status.", "skyzer_beyond.messenger.phase.");
        WebScreens.declare("shipping_terminal", "skyzer_beyond.shop.ui.", "skyzer_beyond.messenger.terminal.",
                "skyzer_beyond.messenger.status.", "skyzer_beyond.messenger.phase.");
        WebScreens.declare("auto_order_terminal", "skyzer_beyond.shop.ui.", "skyzer_beyond.messenger.auto.",
                "skyzer_beyond.messenger.status.", "skyzer_beyond.messenger.phase.");
        WebScreens.declare("auto_shipping_terminal", "skyzer_beyond.messenger.auto.", "skyzer_beyond.messenger.status.",
                "skyzer_beyond.messenger.phase.");
    }

    public static void init(IEventBus modBus) {
        MessengerContent.init();
        declareScreens();
        fr.eriniumgroup.skyzer.messenger.net.MessengerNet.init();
        TerminalHandlers.register();
        fr.eriniumgroup.skyzer.messenger.upgrade.UpgradeContent.init();
        fr.eriniumgroup.skyzer.messenger.auto.AutoContent.init();
        if (net.minecraftforge.fml.ModList.get().isLoaded("oc2r")) {
            fr.eriniumgroup.skyzer.compat.oc2r.Oc2rCompat.init(modBus);
        }
        modBus.addListener((net.minecraftforge.event.BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == fr.eriniumgroup.skyzer.core.registry.ModRegistries.MAIN_TAB.getKey()) {
                e.accept(MessengerContent.ORDER_TERMINAL_ITEM.get());
                e.accept(MessengerContent.SHIPPING_TERMINAL_ITEM.get());
                e.accept(fr.eriniumgroup.skyzer.messenger.auto.AutoContent.ORDER_TERMINAL_ITEM.get());
                e.accept(fr.eriniumgroup.skyzer.messenger.auto.AutoContent.SHIPPING_TERMINAL_ITEM.get());
                fr.eriniumgroup.skyzer.messenger.upgrade.UpgradeContent.all().forEach(u -> e.accept(u.get()));
            }
        });
        net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> fr.eriniumgroup.skyzer.client.messenger.MessengerClient.init(modBus));
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> MessengerCommands.register(e.getDispatcher()));
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) ->
                fr.eriniumgroup.skyzer.messenger.net.FlightTrackSender.forget(e.getEntity().getUUID()));
        MinecraftForge.EVENT_BUS.addListener((ChunkDataEvent.Save e) -> {
            if (e.getLevel() instanceof ServerLevel sl && e.getChunk() instanceof LevelChunk c) {
                MessengerService.get(sl.getServer()).chunkSaved(c);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent e) -> {
            if (e.phase != TickEvent.Phase.END || !MessengerConfig.enabled()) {
                return;
            }
            MinecraftServer server = e.getServer();
            if (server.getTickCount() % 20 == 0) {
                TerminalHandlers.tickStatus(server);
                fr.eriniumgroup.skyzer.messenger.auto.AutoTerminalHandlers.tickStatus(server);
            }
            if (server.getTickCount() % 40 == 0) {
                fr.eriniumgroup.skyzer.messenger.net.FlightTrackSender.tick(server);
            }
            if (server.getTickCount() % MessengerConfig.stepIntervalTicks() != 0) {
                return;
            }
            try {
                MessengerService.get(server).step(server, server.overworld().getGameTime());
            } catch (RuntimeException ex) {
                SkyzerBeyond.LOGGER.error("[skyzer_beyond] Messenger simulation failed", ex);
            }
        });
    }
}
