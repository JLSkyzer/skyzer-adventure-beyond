package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.economy.*;
import fr.eriniumgroup.skyzer.economy.borne.BorneBlock;
import fr.eriniumgroup.skyzer.economy.borne.BorneMenu;
import fr.eriniumgroup.skyzer.economy.borne.BorneOps;
import fr.eriniumgroup.skyzer.economy.borne.DepositContainer;
import fr.eriniumgroup.skyzer.web.HybridMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Borne du Réseau : opérations atomiques, case de dépôt, protection contre les faux joueurs (M2, tâche 8). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BorneGameTests {

    private BorneGameTests() {}

    private static ItemStack stack(Denomination d, int n) {
        return new ItemStack(EconomyContent.CURRENCY.get(d).get(), n);
    }

    private static EconomyService eco(GameTestHelper h) {
        return EconomyService.get(h.getLevel().getServer());
    }

    @GameTest(template = "empty3x3x3")
    public static void depotPuisRetraitAuCentimePres(GameTestHelper h) {
        EconomyService e = eco(h);
        UUID a = UUID.randomUUID();
        SimpleContainer inv = new SimpleContainer(36);
        inv.setItem(0, stack(Denomination.BILL_100, 2));
        inv.setItem(5, stack(Denomination.COIN_10C, 7));
        inv.setItem(9, new ItemStack(Items.DIAMOND));
        var d = BorneOps.depositAll(e, a, inv, 36, "t");
        if (d.cents() != 20_070 || e.balance(a) != 20_070) {
            h.fail("dépôt : " + d.cents());
        }
        if (!inv.getItem(9).is(Items.DIAMOND) || !inv.getItem(0).isEmpty()) {
            h.fail("le diamant doit rester, la monnaie partir");
        }
        if (BorneOps.withdraw(e, a, 15_560, inv, 36, "t") != BorneOps.WithdrawResult.OK) {
            h.fail("retrait refusé");
        }
        long objets = 0;
        for (int i = 0; i < 36; i++) {
            objets += Currency.valueOf(inv.getItem(i));
        }
        if (e.balance(a) != 4_510 || objets != 15_560) {
            h.fail("4,51 + 155,60 attendus : " + e.balance(a) + " / " + objets);
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void retraitNonRepresentableRefuse(GameTestHelper h) {
        EconomyService e = eco(h);
        UUID a = UUID.randomUUID();
        e.credit(a, 1_000, TxType.ADMIN, "t");
        SimpleContainer inv = new SimpleContainer(36);
        if (BorneOps.withdraw(e, a, 5, inv, 36, "t") != BorneOps.WithdrawResult.NOT_REPRESENTABLE || e.balance(a) != 1_000 || !inv.isEmpty()) {
            h.fail("0,05 doit être refusé sans rien changer");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void retraitSansPlaceRefuse(GameTestHelper h) {
        EconomyService e = eco(h);
        UUID a = UUID.randomUUID();
        e.credit(a, 1_000, TxType.ADMIN, "t");
        SimpleContainer inv = new SimpleContainer(36);
        for (int i = 0; i < 36; i++) {
            inv.setItem(i, new ItemStack(Items.DIRT, 64));
        }
        if (BorneOps.withdraw(e, a, 100, inv, 36, "t") != BorneOps.WithdrawResult.NO_SPACE || e.balance(a) != 1_000) {
            h.fail("inventaire plein : débit malgré le refus");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void retraitAuDelaDuSoldeRefuse(GameTestHelper h) {
        EconomyService e = eco(h);
        UUID a = UUID.randomUUID();
        e.credit(a, 1_000, TxType.ADMIN, "t");
        SimpleContainer inv = new SimpleContainer(36);
        if (BorneOps.withdraw(e, a, 1_010, inv, 36, "t") != BorneOps.WithdrawResult.INSUFFICIENT_FUNDS || e.balance(a) != 1_000) {
            h.fail("retrait au-delà du solde");
        }
        if (BorneOps.withdraw(e, a, 0, inv, 36, "t") != BorneOps.WithdrawResult.INVALID_AMOUNT) {
            h.fail("montant nul accepté");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void caseDeDepotConvertitALInstant(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "Bn" + Integer.toString(new java.util.Random().nextInt(1_000_000), 36));
        EconomyService e = eco(h);
        long before = e.balance(p.getUUID());
        DepositContainer c = new DepositContainer(p, "t");
        if (c.canPlaceItem(0, new ItemStack(Items.DIAMOND))) {
            h.fail("un diamant ne se dépose pas");
        }
        c.setItem(0, stack(Denomination.COIN_5, 3));
        if (e.balance(p.getUUID()) != before + 1_500 || !c.getItem(0).isEmpty()) {
            h.fail("dépôt immédiat : " + e.balance(p.getUUID()));
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void fauxJoueurRefuse(GameTestHelper h) {
        BlockPos rel = new BlockPos(1, 1, 1);
        h.setBlock(rel, EconomyContent.BORNE.get().defaultBlockState());
        var fake = FakePlayerFactory.getMinecraft(h.getLevel());
        BlockPos abs = h.absolutePos(rel);
        InteractionResult r = EconomyContent.BORNE.get().defaultBlockState().use(h.getLevel(), fake, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs), net.minecraft.core.Direction.UP, abs, false));
        if (r != InteractionResult.FAIL || fake.containerMenu instanceof BorneMenu) {
            h.fail("un faux joueur a ouvert la Borne : " + r);
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void lesZonesCouvrentToutesLesCases(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "Bz" + Integer.toString(new java.util.Random().nextInt(1_000_000), 36));
        BorneMenu m = new BorneMenu(1, p.getInventory(), BlockPos.ZERO);
        var unc = HybridMenus.uncoveredSlots(m);
        if (!unc.isEmpty()) {
            h.fail("cases hors zones : " + unc);
        }
        h.succeed();
    }

    private static ServerPlayer player(GameTestHelper h, String prefix) {
        return TestPlayers.join(h, prefix + Integer.toString(new java.util.Random().nextInt(1_000_000), 36));
    }

    @GameTest(template = "empty3x3x3")
    public static void withdrawSansMenuOuvertIgnore(GameTestHelper h) {
        ServerPlayer p = player(h, "Wd");
        EconomyService e = eco(h);
        e.credit(p.getUUID(), 10_000, TxType.ADMIN, "t");
        fr.eriniumgroup.skyzer.economy.borne.BorneActions.withdraw(p, "10");
        if (e.balance(p.getUUID()) != 10_000) {
            h.fail("débit sans Borne ouverte");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void actionsAvecBorneOuverte(GameTestHelper h) {
        BlockPos rel = new BlockPos(1, 1, 1), abs = h.absolutePos(rel);
        h.setBlock(rel, EconomyContent.BORNE.get().defaultBlockState());
        ServerPlayer p = player(h, "Ab"), q = player(h, "Bb");
        p.teleportTo(h.getLevel(), abs.getX() + 0.5, abs.getY() + 1, abs.getZ() + 0.5, 0, 0);
        EconomyService e = eco(h);
        e.credit(p.getUUID(), 10_000, TxType.ADMIN, "t");
        p.containerMenu = new BorneMenu(7, p.getInventory(), abs);
        fr.eriniumgroup.skyzer.web.WebSessions.open(p, "borne", abs);
        fr.eriniumgroup.skyzer.economy.borne.BorneActions.withdraw(p, "12,345");
        if (e.balance(p.getUUID()) != 10_000) {
            h.fail("montant illisible accepté");
        }
        fr.eriniumgroup.skyzer.economy.borne.BorneActions.withdraw(p, "10");
        if (e.balance(p.getUUID()) != 9_000) {
            h.fail("retrait de 10 : " + e.balance(p.getUUID()));
        }
        fr.eriniumgroup.skyzer.economy.borne.BorneActions.transfer(p, q.getGameProfile().getName(), "20");
        if (e.balance(p.getUUID()) != 7_000 || e.balance(q.getUUID()) != 2_000) {
            h.fail("virement : " + e.balance(p.getUUID()) + " / " + e.balance(q.getUUID()));
        }
        fr.eriniumgroup.skyzer.economy.borne.BorneActions.deposit(p);
        if (e.balance(p.getUUID()) != 8_000) {
            h.fail("dépôt des 10 retirés : " + e.balance(p.getUUID()));
        }
        // la session pointe une autre position : tout est refusé
        fr.eriniumgroup.skyzer.web.WebSessions.open(p, "borne", abs.above(5));
        fr.eriniumgroup.skyzer.economy.borne.BorneActions.withdraw(p, "10");
        if (e.balance(p.getUUID()) != 8_000) {
            h.fail("position de session ignorée");
        }
        h.succeed();
    }
}
