package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Commandes /balance /pay /baltop /eco (M2, tâche 7). Noms uniques : les comptes survivent d'un test à l'autre. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EconomyCommandGameTests {

    private EconomyCommandGameTests() {}

    private static String name(String p) {
        return p + Integer.toString(new java.util.Random().nextInt(1_000_000), 36);
    }

    private static void run(ServerPlayer p, String cmd) {
        p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), cmd);
    }

    @GameTest(template = "empty3x3x3")
    public static void payAvecVirgule(GameTestHelper h) {
        ServerPlayer steve = TestPlayers.join(h, name("Sv")), alex = TestPlayers.join(h, name("Ax"));
        EconomyService e = EconomyService.get(h.getLevel().getServer());
        e.credit(steve.getUUID(), 10_000, TxType.ADMIN, "t");
        run(steve, "pay " + alex.getGameProfile().getName() + " 12,50");
        if (e.balance(steve.getUUID()) != 8_750 || e.balance(alex.getUUID()) != 1_250) {
            h.fail("soldes : " + e.balance(steve.getUUID()) + " / " + e.balance(alex.getUUID()));
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void payJoueurInconnuRefuse(GameTestHelper h) {
        ServerPlayer steve = TestPlayers.join(h, name("Sv"));
        TestPlayers.systemMessages(steve);
        String ghost = name("zz");
        run(steve, "pay " + ghost + " 1");
        List<Component> msgs = TestPlayers.systemMessages(steve);
        boolean unknown = msgs.stream().anyMatch(c -> c.getString().contains("Joueur inconnu") || c.getString().contains("Unknown player")
                || c.getString().contains("unknown_player"));
        if (!unknown) {
            h.fail("message d'inconnu absent : " + msgs);
        }
        if (steve.server.getProfileCache() != null && steve.server.getProfileCache().get(ghost).isPresent()) {
            h.fail("un profil a été créé pour un inconnu");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void ecoSetDifference(GameTestHelper h) {
        ServerPlayer steve = TestPlayers.join(h, name("Sv")), op = TestPlayers.join(h, name("Op"));
        TestPlayers.op(op);
        EconomyService e = EconomyService.get(h.getLevel().getServer());
        e.credit(steve.getUUID(), 8_750, TxType.ADMIN, "t");
        run(op, "eco set " + steve.getGameProfile().getName() + " 5");
        if (e.balance(steve.getUUID()) != 500 || e.history(steve.getUUID()).get(0).type() != TxType.ADMIN
                || e.history(steve.getUUID()).get(0).delta() != -8_250) {
            h.fail("set : " + e.balance(steve.getUUID()));
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void ecoTakeAuDelaRefuse(GameTestHelper h) {
        ServerPlayer steve = TestPlayers.join(h, name("Sv")), op = TestPlayers.join(h, name("Op"));
        TestPlayers.op(op);
        EconomyService e = EconomyService.get(h.getLevel().getServer());
        e.credit(steve.getUUID(), 1_000, TxType.ADMIN, "t");
        run(op, "eco take " + steve.getGameProfile().getName() + " 11");
        if (e.balance(steve.getUUID()) != 1_000) {
            h.fail("retrait au-delà du solde accepté");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void ecoSansStaffRefuse(GameTestHelper h) {
        ServerPlayer steve = TestPlayers.join(h, name("Sv"));
        EconomyService e = EconomyService.get(h.getLevel().getServer());
        run(steve, "eco give " + steve.getGameProfile().getName() + " 100");
        if (e.balance(steve.getUUID()) != 0) {
            h.fail("un joueur sans permission s'est crédité");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void balanceDAutruiSansPermissionRefuse(GameTestHelper h) {
        ServerPlayer steve = TestPlayers.join(h, name("Sv")), alex = TestPlayers.join(h, name("Ax"));
        TestPlayers.systemMessages(steve);
        EconomyService.get(h.getLevel().getServer()).credit(alex.getUUID(), 4_242, TxType.ADMIN, "t");
        run(steve, "balance " + alex.getGameProfile().getName());
        boolean leaked = TestPlayers.systemMessages(steve).stream().anyMatch(c -> c.getString().contains("42,42") || c.getString().contains("42.42"));
        if (leaked) {
            h.fail("le solde d'autrui a été révélé");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void baltopListeLesPlusRiches(GameTestHelper h) {
        ServerPlayer rich = TestPlayers.join(h, name("Ri"));
        EconomyService e = EconomyService.get(h.getLevel().getServer());
        e.credit(rich.getUUID(), 99_000_000_000L, TxType.ADMIN, "t");
        var top = e.top(100_000, id -> false);
        if (top.stream().noneMatch(b -> b.uuid().equals(rich.getUUID()))) {
            h.fail("classement : " + top);
        }
        if (!e.top(100_000, id -> id.equals(rich.getUUID())).stream().noneMatch(b -> b.uuid().equals(rich.getUUID()))) {
            h.fail("exclusion ignorée");
        }
        h.succeed();
    }
}
