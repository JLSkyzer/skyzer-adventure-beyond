package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.crew.Crest;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.essentials.util.Hidden;
import fr.eriniumgroup.skyzer.screens.ScreensServerConfig;
import fr.eriniumgroup.skyzer.screens.debug.DebugSummary;
import fr.eriniumgroup.skyzer.screens.debug.DebugSummaryNet;
import fr.eriniumgroup.skyzer.screens.debug.DebugSummaryProviders;
import fr.eriniumgroup.skyzer.screens.inventory.InventoryStatusNet;
import fr.eriniumgroup.skyzer.screens.pause.PauseStatus;
import fr.eriniumgroup.skyzer.screens.tab.TabStatus;
import fr.eriniumgroup.skyzer.screens.tab.TabStatusNet;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Carte Skyzer du F3 (M10, tâche 11). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ScreensGameTests {

    private ScreensGameTests() {}

    private static void need(GameTestHelper h, boolean ok, String message) {
        if (!ok) {
            h.fail(message);
        }
    }

    @GameTest(template = "empty3x3x3")
    public static void resumeF3ContientLeSolde(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "F3Solde");
        EconomyService eco = EconomyService.get(p.server);
        long before = eco.balance(p.getUUID());
        need(h, eco.credit(p.getUUID(), 123_450, TxType.ADMIN, "f3").ok(), "crédit");
        DebugSummary s = DebugSummaryProviders.build(p);
        need(h, s.balanceCents() == before + 123_450, "solde lu " + s.balanceCents());
        need(h, s.messengersInFlight() == 0, "Messagers " + s.messengersInFlight());
        need(h, s.contractsActive() >= 0, "contrats " + s.contractsActive());
        need(h, s.reputation().length == 3 && s.tiers().length == 3, "trois Ordres");
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void valeurF3NonFournieAMoinsUn(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "F3Manque");
        var removed = DebugSummaryProviders.clearForTest(DebugSummaryProviders.CONTRACTS_ACTIVE);
        try {
            need(h, removed != null, "fournisseur des contrats absent");
            need(h, DebugSummaryProviders.build(p).contractsActive() == -1, "valeur attendue : -1");
        } finally {
            if (removed != null) {
                DebugSummaryProviders.register(DebugSummaryProviders.CONTRACTS_ACTIVE, removed);
            }
        }
        TestPlayers.leave(p);
        h.succeed();
    }

    /** Un seul test touche les réglages : ils sont globaux, les tests tournent en parallèle d'un tick à l'autre. */
    @GameTest(template = "empty3x3x3")
    public static void demandesF3FreineesEtReglagesCoupes(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "F3Frein");
        boolean summary = ScreensServerConfig.DEBUG_SUMMARY.get();
        boolean enabled = ScreensServerConfig.ENABLED.get();
        try {
            need(h, DebugSummaryNet.handle(p), "première demande refusée");
            need(h, !DebugSummaryNet.handle(p), "seconde demande au même tick acceptée");
            DebugSummaryNet.forget(p.getUUID());
            ScreensServerConfig.DEBUG_SUMMARY.set(false);
            need(h, !DebugSummaryNet.handle(p), "debugSummary=false répond");
            ScreensServerConfig.DEBUG_SUMMARY.set(true);
            ScreensServerConfig.ENABLED.set(false);
            need(h, !DebugSummaryNet.handle(p), "screens.enabled=false répond");
        } finally {
            ScreensServerConfig.DEBUG_SUMMARY.set(summary);
            ScreensServerConfig.ENABLED.set(enabled);
            DebugSummaryNet.forget(p.getUUID());
        }
        TestPlayers.leave(p);
        h.succeed();
    }

    /** La liste des joueurs : un invisible n'est envoyé qu'à ceux qui peuvent le voir, l'Équipage suit le joueur. */
    @GameTest(template = "empty3x3x3")
    public static void listeSansLesInvisibles(GameTestHelper h) {
        ServerPlayer viewer = TestPlayers.join(h, "TabVoit"), other = TestPlayers.join(h, "TabCache");
        EconomyService.get(viewer.server).credit(other.getUUID(), 1_000_000, TxType.ADMIN, "tab");
        CrewService crews = CrewService.get(viewer.server);
        try {
            need(h, crews.found(other, "Liste Tab", "TABZ", new Crest("star", "moon", 0x123456, 0xFEDCBA)).ok(), "Équipage non fondé");
            var seen = TabStatusNet.of(viewer).players().stream().filter(t -> t.id().equals(other.getUUID())).findFirst().orElse(null);
            need(h, seen != null && seen.crew().equals("TABZ") && seen.crest().primary() == 0x123456, "Équipage absent de la liste : " + seen);
            need(h, seen.dimension().equals(other.level().dimension().location()), "monde " + seen.dimension());
            Hidden.set(other.getUUID(), true);
            need(h, TabStatusNet.of(viewer).players().stream().noneMatch(t -> t.id().equals(other.getUUID())), "invisible envoyé");
            need(h, TabStatusNet.of(other).players().stream().anyMatch(t -> t.id().equals(other.getUUID())), "l'invisible ne se voit plus");
        } finally {
            Hidden.set(other.getUUID(), false);
            crews.of(other.getUUID()).ifPresent(c -> crews.dissolve(other, c.name()));
        }
        TestPlayers.leave(other);
        TestPlayers.leave(viewer);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void chargeDuServeurSelonLeReglage(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "TabCharge");
        boolean load = ScreensServerConfig.LOAD.get();
        try {
            ScreensServerConfig.LOAD.set(true);
            TabStatus s = TabStatusNet.of(p);
            need(h, s.tickMs() >= 0 && s.worlds().stream().anyMatch(w -> w.id().equals(Level.OVERWORLD.location())), "charge absente");
            ScreensServerConfig.LOAD.set(false);
            need(h, TabStatusNet.of(p).tickMs() < 0 && TabStatusNet.of(p).worlds().isEmpty(), "charge envoyée malgré le réglage");
        } finally {
            ScreensServerConfig.LOAD.set(load);
        }
        TestPlayers.leave(p);
        h.succeed();
    }

    /** L'inventaire et le menu Échap lisent les mêmes lignes. */
    @GameTest(template = "empty3x3x3")
    public static void boutonsDeLInventaire(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "InvLignes");
        InventoryStatusNet.Status s = InventoryStatusNet.of(p);
        // une ligne par onglet du livre, plus les Kits ; les Échanges seulement quand une demande attend
        java.util.Set<String> want = new java.util.HashSet<>(PauseStatus.lines(p).keySet());
        want.add("kits");
        need(h, s.lines().keySet().equals(want), "lignes " + s.lines().keySet());
        need(h, s.crest() == null && !s.balance().isBlank(), "solde " + s.balance());
        TestPlayers.leave(p);
        h.succeed();
    }
}
