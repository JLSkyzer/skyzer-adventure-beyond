package fr.eriniumgroup.skyzer.contracts;

import fr.eriniumgroup.skyzer.chronicles.book.BookTabs;
import fr.eriniumgroup.skyzer.contracts.block.ContractsContent;
import fr.eriniumgroup.skyzer.contracts.board.ContractLeaderboards;
import fr.eriniumgroup.skyzer.contracts.category.ContractCategories;
import fr.eriniumgroup.skyzer.contracts.category.OrdersCategory;
import fr.eriniumgroup.skyzer.contracts.collect.ContractPoolCache;
import fr.eriniumgroup.skyzer.contracts.command.ContractsCommands;
import fr.eriniumgroup.skyzer.contracts.network.ContractsNetwork;
import fr.eriniumgroup.skyzer.contracts.profile.CosmeticTicker;
import fr.eriniumgroup.skyzer.contracts.profile.NameFormatEvents;
import fr.eriniumgroup.skyzer.contracts.reputation.ReputationUnlocks;
import fr.eriniumgroup.skyzer.contracts.reward.CosmeticReward;
import fr.eriniumgroup.skyzer.contracts.reward.ReputationReward;
import fr.eriniumgroup.skyzer.contracts.reward.TitleReward;
import fr.eriniumgroup.skyzer.contracts.tracking.ContractEvents;
import fr.eriniumgroup.skyzer.contracts.tracking.ExploreTicker;
import fr.eriniumgroup.skyzer.contracts.web.ContractsScreen;
import fr.eriniumgroup.skyzer.contracts.web.PlaqueScreen;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.economy.reward.RewardTypes;
import fr.eriniumgroup.skyzer.sceau.SceauAuthenticatedEvent;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;

/** Branchement des Contrats, des Ordres, des titres et des cosmétiques (M8). */
public final class ContractsSetup {

    private ContractsSetup() {}

    public static void init(IEventBus modBus) {
        ContractsContent.init();
        ContractsPermissions.init();
        RewardTypes.register("reputation", ReputationReward.CODEC);
        RewardTypes.register("title", TitleReward.CODEC);
        RewardTypes.register("cosmetic", CosmeticReward.CODEC);
        ContractCategories.register(new OrdersCategory());
        ContractsNetwork.init();
        declareScreens();
        BookTabs.register("contracts", ContractsScreen.SCREEN, 10);
        ContractsScreen.register();
        PlaqueScreen.register();
        ContractService.addListener(ContractsScreen::changed);
        ContractLeaderboards.register();

        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
                e.accept(ContractsContent.TABLEAU_CONTRATS_ITEM.get());
                e.accept(ContractsContent.PLAQUE_ORDRE_ITEM.get());
            }
        });
        MinecraftForge.EVENT_BUS.addListener((ServerStartingEvent e) -> ContractsFiles.reload());
        MinecraftForge.EVENT_BUS.addListener((ServerStartedEvent e) -> {
            // le serveur de GameTests ne tire rien : les essais posent leurs propres pools
            if (!(e.getServer() instanceof GameTestServer)) {
                try {
                    ContractPoolCache.rebuild(e.getServer());
                } catch (RuntimeException | LinkageError ex) {
                    fr.eriniumgroup.skyzer.SkyzerBeyond.LOGGER.error("[Contracts] could not build the pools", ex);
                }
            }
        });
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            ContractPoolCache.clear();
            ContractService.reset();
        });
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> ContractsCommands.register(e.getDispatcher()));
        MinecraftForge.EVENT_BUS.addListener((SceauAuthenticatedEvent e) -> ContractEvents.joined(e.getPlayer()));
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> ContractService.left(e.getEntity().getUUID()));
        MinecraftForge.EVENT_BUS.addListener(ReputationUnlocks::onChanged);

        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, ContractEvents::drops);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, ContractEvents::fished);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, ContractEvents::broken);
        MinecraftForge.EVENT_BUS.addListener(ContractEvents::crafted);
        MinecraftForge.EVENT_BUS.addListener(ContractEvents::smelted);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, ContractEvents::death);
        MinecraftForge.EVENT_BUS.addListener(ExploreTicker::onTick);
        MinecraftForge.EVENT_BUS.addListener(CosmeticTicker::onTick);
        // après les mods qui composent le nom : le titre reste devant
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, NameFormatEvents::displayName);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, NameFormatEvents::tabName);

        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> fr.eriniumgroup.skyzer.client.contracts.ContractsClientSetup.init(modBus));
    }

    /** Écrans web des Contrats (arguments littéraux, lus par un test des sources). */
    public static void declareScreens() {
        WebScreens.declare("contracts", "skyzer_beyond.contracts.ui.", "skyzer_beyond.order.", "skyzer_beyond.book.tab.");
        WebScreens.declare("plaque_ordre", "skyzer_beyond.contracts.ui.", "skyzer_beyond.order.");
    }
}
