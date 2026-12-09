package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PermissionGameTests {

    private PermissionGameTests() {}

    @GameTest(template = "empty3x3x3")
    public static void unJoueurOrdinaireNEstPasStaff(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "PermOrdinaire");
        if (Perms.isStaff(p)) {
            h.fail("un joueur ordinaire est staff");
        }
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void unOpNiveau2EstStaff(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "PermOp");
        TestPlayers.op(p);
        if (!Perms.isStaff(p)) {
            h.fail("un op niveau 2 n'est pas staff");
        }
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void commandeOuverteAuxJoueursParDefaut(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "PermCommande");
        if (!Perms.command("skz.test", true).test(p.createCommandSourceStack())) {
            h.fail("commande ouverte refusée");
        }
        if (Perms.command("skz.test2", false).test(p.createCommandSourceStack())) {
            h.fail("commande fermée acceptée");
        }
        TestPlayers.op(p);
        if (!Perms.command("skz.test2", false).test(p.createCommandSourceStack())) {
            h.fail("op refusé");
        }
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void laConsolePasseToujours(GameTestHelper h) {
        if (!Perms.command("x", false).test(h.getLevel().getServer().createCommandSourceStack())) {
            h.fail("la console est refusée");
        }
        h.succeed();
    }
}
