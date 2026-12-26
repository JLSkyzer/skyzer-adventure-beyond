package fr.eriniumgroup.skyzer.screens;

import fr.eriniumgroup.skyzer.contracts.ContractService;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.screens.debug.DebugSummaryNet;
import fr.eriniumgroup.skyzer.screens.debug.DebugSummaryProviders;
import fr.eriniumgroup.skyzer.screens.inventory.InventoryStatusNet;
import fr.eriniumgroup.skyzer.screens.pause.PauseStatus;
import fr.eriniumgroup.skyzer.screens.tab.TabStatusNet;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;

/** Écrans hors jeu (M10) : accueil, F3 en cartes, relais du chargement. Les réglages vivent dans les deux TOML. */
public final class ScreensSetup {

    private ScreensSetup() {}

    public static void init(IEventBus modBus) {
        WebScreens.declare("title", "skyzer_beyond.screens.title.");
        PauseStatus.register();
        DebugSummaryNet.init();
        InventoryStatusNet.init();
        TabStatusNet.init();
        DebugSummaryProviders.register(DebugSummaryProviders.BALANCE,
                p -> EconomyService.get(p.server).balance(p.getUUID()));
        DebugSummaryProviders.register(DebugSummaryProviders.MESSENGERS_IN_FLIGHT,
                p -> MessengerService.get(p.server).flightsOf(p.getUUID(), p.server.overworld().getGameTime()).size());
        DebugSummaryProviders.register(DebugSummaryProviders.CONTRACTS_ACTIVE,
                p -> ContractService.get(p.server).summary(p.getUUID()).active());
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            DebugSummaryNet.forget(e.getEntity().getUUID());
            InventoryStatusNet.forget(e.getEntity().getUUID());
            TabStatusNet.forget(e.getEntity().getUUID());
        });
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> fr.eriniumgroup.skyzer.client.screens.ScreensClientSetup.init(modBus));
    }
}
