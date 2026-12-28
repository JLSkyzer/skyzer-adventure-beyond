package fr.eriniumgroup.skyzer.crew;

import fr.eriniumgroup.skyzer.chronicles.book.BookTabs;
import fr.eriniumgroup.skyzer.compat.xaero.XaeroCrewTracker;
import fr.eriniumgroup.skyzer.contracts.ContractService;
import fr.eriniumgroup.skyzer.crew.contract.CrewContracts;
import fr.eriniumgroup.skyzer.crew.crest.CrestLibrary;
import fr.eriniumgroup.skyzer.crew.crest.CrestNet;
import fr.eriniumgroup.skyzer.crew.web.CrewScreen;
import fr.eriniumgroup.skyzer.essentials.command.EriniumCommandMapping;
import fr.eriniumgroup.skyzer.spawn.board.LeaderboardEntry;
import fr.eriniumgroup.skyzer.spawn.board.Leaderboards;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.Comparator;
import java.util.List;
import java.util.function.ToLongBiFunction;

/** Branchement des Équipages. */
public final class CrewSetup {

    private CrewSetup() {}

    /** Écran web (aussi appelé par les tests). */
    public static void declareScreens() {
        WebScreens.declare("crew", "skyzer_beyond.crew.ui.", "skyzer_beyond.domain.ui.action.", "skyzer_beyond.book.tab.");
    }

    public static void init(IEventBus modBus) {
        CrewPermissions.init();
        declareScreens();
        EriniumCommandMapping.addRoots("crew", "c", "ca");
        BookTabs.register("crew", CrewScreen.SCREEN, 5);
        CrewScreen.register();
        CrestNet.init();
        ContractService.addProgressListener(CrewContracts::onProgress);
        Leaderboards.register("crew_vault", (server, n) -> top(server, n, (s, c) -> CrewService.get(s).vault(c)), Leaderboards.ValueFormat.MONEY);
        Leaderboards.register("crew_contracts", (server, n) -> top(server, n, (s, c) -> CrewContracts.get(s).completed(c.id())));

        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener((RegisterCommandsEvent e) -> CrewCommands.register(e.getDispatcher()));
        bus.addListener((ServerAboutToStartEvent e) -> {
            CrewIndex.clear();
            CrestLibrary.SERVER.reload();
        });
        bus.addListener((ServerStartingEvent e) -> CrewService.get(e.getServer()).rebuildIndex());
        bus.addListener((ServerStoppedEvent e) -> {
            CrewIndex.clear();
            CrewChat.clear();
            CrewService.setClockForTest(null);
        });
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && CrewConfig.enabled()) {
                CrestNet.send(p);
                CrewService.get(p.server).onLogin(p);
            }
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> CrewChat.forget(e.getEntity().getUUID()));
        bus.addListener(EventPriority.LOW, CrewChat::onChat);
        bus.addListener(EventPriority.HIGH, CrewCombat::onAttack);
        bus.addListener(EventPriority.HIGH, CrewCombat::onMelee);
        bus.addListener(CrewSetup::changed);
        bus.addListener(XaeroCrewTracker::onServerStarted);
    }

    private static List<LeaderboardEntry> top(MinecraftServer server, int n, ToLongBiFunction<MinecraftServer, Crew> value) {
        return CrewService.get(server).all().stream()
                .map(c -> new LeaderboardEntry(c.id(), c.name(), value.applyAsLong(server, c)))
                .filter(e -> e.value() > 0)
                .sorted(Comparator.comparingLong(LeaderboardEntry::value).reversed().thenComparing(LeaderboardEntry::name))
                .limit(n).toList();
    }

    private static void changed(CrewEvent e) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        if (e.kind() == CrewEvent.Kind.DISSOLVED) {
            CrewContracts.get(server).forget(e.crew().id());
            CrewChat.forgetCrew(e.crew().id());
        }
        if (e.player() != null) {
            refreshName(server.getPlayerList().getPlayer(e.player()));
        }
        CrewService.get(server).online(e.crew()).forEach(CrewSetup::refreshName);
        CrewScreen.onCrewEvent(e, server);
    }

    /** Le sigle est dans le nom affiché et dans la liste des joueurs. */
    private static void refreshName(@javax.annotation.Nullable ServerPlayer p) {
        if (p != null) {
            p.refreshDisplayName();
            p.refreshTabListName();
        }
    }
}
