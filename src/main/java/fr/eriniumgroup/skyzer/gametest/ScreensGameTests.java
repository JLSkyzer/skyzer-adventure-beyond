package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.screens.ScreensServerConfig;
import fr.eriniumgroup.skyzer.screens.debug.DebugSummary;
import fr.eriniumgroup.skyzer.screens.debug.DebugSummaryNet;
import fr.eriniumgroup.skyzer.screens.debug.DebugSummaryProviders;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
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
}
