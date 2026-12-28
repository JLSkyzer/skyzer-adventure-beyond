package fr.eriniumgroup.skyzer.domain;

import fr.eriniumgroup.skyzer.chronicles.book.BookTabs;
import fr.eriniumgroup.skyzer.client.domain.DomainBorders;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.crew.CrewEvent;
import fr.eriniumgroup.skyzer.domain.beacon.BeaconPreview;
import fr.eriniumgroup.skyzer.domain.beacon.DomainBeaconBlockEntity;
import fr.eriniumgroup.skyzer.domain.net.DomainNetwork;
import fr.eriniumgroup.skyzer.domain.net.DomainTracker;
import fr.eriniumgroup.skyzer.domain.web.DomainScreen;
import fr.eriniumgroup.skyzer.domain.web.PlotScreen;
import fr.eriniumgroup.skyzer.essentials.command.EriniumCommandMapping;
import fr.eriniumgroup.skyzer.protection.guard.OpenContainers;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import fr.eriniumgroup.skyzer.compat.architectury.ArchitecturyTerrain;
import fr.eriniumgroup.skyzer.compat.sophisticated.SophisticatedTerrain;
import fr.eriniumgroup.skyzer.compat.tacz.TaczTerrain;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.server.ServerLifecycleHooks;

/** Branchement des Domaines. */
public final class DomainSetup {

    private DomainSetup() {}

    /** Écran web (aussi appelé par les tests). */
    public static void declareScreens() {
        WebScreens.declare("domain", "skyzer_beyond.domain.ui.", "skyzer_beyond.book.tab.");
        WebScreens.declare("parcelle", "skyzer_beyond.domain.ui.");
    }

    public static void init(IEventBus modBus) {
        DomainPermissions.init();
        DomainContent.init();
        DomainNetwork.register();
        declareScreens();
        EriniumCommandMapping.addRoots("domain");
        BookTabs.register("domain", DomainScreen.SCREEN, 6);
        DomainScreen.register();
        PlotScreen.register();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DomainBorders.init(modBus));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
                e.accept(DomainContent.BEACON_ITEM.get());
            }
        });

        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            if (ModList.get().isLoaded("tacz")) {
                TaczTerrain.init();
            }
            if (ModList.get().isLoaded("sophisticatedcore")) {
                SophisticatedTerrain.init();
            }
            if (ModList.get().isLoaded("architectury")) {
                ArchitecturyTerrain.init();
            }
            DomainLoader.init();
        }));

        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener((RegisterCommandsEvent e) -> DomainCommands.register(e.getDispatcher()));
        bus.addListener((ServerAboutToStartEvent e) -> DomainIndex.clear());
        bus.addListener((ServerStartingEvent e) -> DomainService.get(e.getServer()).rebuildIndex());
        bus.addListener((ServerStoppedEvent e) -> {
            DomainIndex.clear();
            DomainTracker.clear();
            DomainWatch.clear();
        });
        bus.addListener((ServerStoppingEvent e) -> DomainLoader.stop(e.getServer()));
        bus.addListener(EventPriority.HIGHEST, PlotSelection::onClick);
        bus.addListener(DomainSetup::spawning);
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                DomainService.get(p.server).onLogin(p);
                DomainTracker.sync(p, true);
            }
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                DomainService.get(p.server).onLogout(p);
            }
            DomainTracker.forget(e.getEntity().getUUID());
            BeaconPreview.forget(e.getEntity().getUUID());
            DomainScreen.forget(e.getEntity().getUUID());
            PlotSelection.forget(e.getEntity().getUUID());
        });
        // la dernière à parler : la pose a été acceptée par tout le monde, le Domaine peut naître
        bus.addListener(EventPriority.LOWEST, DomainSetup::placed);
        bus.addListener(DomainSetup::tick);
        bus.addListener(DomainSetup::crewChanged);
        bus.addListener(DomainSetup::domainChanged);
    }

    /** Voile : la nuit n'engendre plus rien dans les chunks choisis. Les générateurs, eux, marchent toujours. */
    private static void spawning(MobSpawnEvent.PositionCheck e) {
        if (e.getSpawnType() != MobSpawnType.NATURAL || !(e.getEntity() instanceof Enemy) || DomainIndex.isEmpty()) {
            return;
        }
        BlockPos at = BlockPos.containing(e.getX(), e.getY(), e.getZ());
        Domain d = DomainIndex.at(e.getLevel().getLevel().dimension(), at);
        if (d != null && d.active(Upgrade.VEIL) > 0 && d.veiled().contains(ChunkPos.asLong(at))) {
            e.setResult(Event.Result.DENY);
        }
    }

    private static void placed(BlockEvent.EntityPlaceEvent e) {
        if (!e.getPlacedBlock().is(DomainContent.BEACON.get()) || !(e.getEntity() instanceof ServerPlayer p) || !(e.getLevel() instanceof ServerLevel level)) {
            return;
        }
        boolean crew = level.getBlockEntity(e.getPos()) instanceof DomainBeaconBlockEntity be && be.forCrew;
        DomainResult r = DomainService.get(p.server).create(p, level, e.getPos(), crew);
        if (!r.ok()) {
            e.setCanceled(true);
        }
        p.displayClientMessage(r.text(), true);
    }

    private static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = e.getServer();
        int t = server.getTickCount();
        DomainService.get(server).returnBlocks();
        if (t % 10 == 0) {
            server.getPlayerList().getPlayers().forEach(BeaconPreview::tick);
        }
        if (t % 20 == 5) {
            server.getPlayerList().getPlayers().forEach(DomainTracker::tick);
        }
        if (t % 100 == 50) {
            DomainLoader.tick(server);
        }
        if (t % 1200 == 600) {
            DomainService.get(server).tick();
        }
    }

    private static void crewChanged(CrewEvent e) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        DomainService s = DomainService.get(server);
        s.onCrewEvent(e);
        s.rebuildIndex(); // relations et couleurs ont pu changer
        OpenContainers.recheck(server);
    }

    private static void domainChanged(DomainEvent e) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            OpenContainers.recheck(server);
            DomainScreen.refresh(server, e.domain());
        }
    }
}
