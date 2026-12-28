package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.economy.PaymentService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.economy.journal.TransactionJournal;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.stream.Stream;

/** Économie : service et paiements (M2, tâche 4). Les comptes sont des UUID fictifs, jamais des joueurs. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EconomyGameTests {

    private EconomyGameTests() {}

    private static UUID uid() {
        return UUID.randomUUID();
    }

    private static EconomyService eco(GameTestHelper h) {
        return EconomyService.get(h.getLevel().getServer());
    }

    @GameTest(template = "empty3x3x3")
    public static void creditDebitTransfertDetruire(GameTestHelper h) {
        EconomyService e = eco(h);
        UUID a = uid(), b = uid();
        if (!e.credit(a, 10_000, TxType.ADMIN, "t").ok()) {
            h.fail("crédit");
        }
        if (e.debit(a, 10_001, TxType.ADMIN, "t").ok()) {
            h.fail("débit au-delà du solde accepté");
        }
        if (e.transfer(a, b, 2_500, TxType.PAY, "t").balanceAfter() != 7_500) {
            h.fail("solde émetteur");
        }
        if (!(e.destroy(a, 500, TxType.FEE, "t").ok() && e.balance(a) == 7_000 && e.balance(b) == 2_500)) {
            h.fail("soldes");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void debordementRefuse(GameTestHelper h) {
        EconomyService e = eco(h);
        UUID a = uid();
        if (!e.credit(a, Money.MAX_CENTS, TxType.ADMIN, "t").ok() || e.credit(a, 1, TxType.ADMIN, "t").ok()
                || e.credit(a, 0, TxType.ADMIN, "t").ok() || e.credit(a, -5, TxType.ADMIN, "t").ok()) {
            h.fail("règles de montant");
        }
        if (e.balance(a) != Money.MAX_CENTS || e.history(a).size() != 1) {
            h.fail("solde ou historique modifié par un refus");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void historiqueLimiteA50(GameTestHelper h) {
        EconomyService e = eco(h);
        UUID a = uid();
        for (int i = 0; i < 60; i++) {
            e.credit(a, 1, TxType.ADMIN, "t");
        }
        var hist = e.history(a);
        if (hist.size() != 50 || hist.get(0).balanceAfter() != 60 || hist.get(49).balanceAfter() != 11) {
            h.fail("anneau de 50 incorrect : " + hist.size());
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void horsDuFilServeurInterdit(GameTestHelper h) {
        EconomyService e = eco(h);
        try {
            CompletableFuture.runAsync(() -> e.credit(uid(), 1, TxType.ADMIN, "t")).get();
            h.fail("l'appel hors du fil serveur a été accepté");
        } catch (ExecutionException ex) {
            if (!(ex.getCause() instanceof IllegalStateException)) {
                h.fail("mauvaise exception : " + ex.getCause());
            }
        } catch (InterruptedException ex) {
            h.fail("interrompu");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void payTaxe0Puis5(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        EconomyService e = eco(h);
        UUID a = uid(), b = uid();
        e.credit(a, 10_000, TxType.ADMIN, "t");
        PaymentService.pay(s, a, b, 1_000, 0, "p1");
        if (e.balance(a) != 9_000 || e.balance(b) != 1_000) {
            h.fail("taxe 0 : " + e.balance(a) + " / " + e.balance(b));
        }
        PaymentService.pay(s, a, b, 1_000, 500, "p2");
        if (e.balance(a) != 7_950 || e.balance(b) != 2_000 || e.history(a).get(0).type() != TxType.TAX) {
            h.fail("taxe 5 % : " + e.balance(a) + " / " + e.balance(b));
        }
        if (PaymentService.pay(s, a, b, 7_950, 500, "p3").ok() || e.balance(a) != 7_950 || e.balance(b) != 2_000) {
            h.fail("paiement sans de quoi payer la taxe accepté");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void journalEcrit(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        EconomyService e = eco(h);
        UUID a = uid(), b = uid();
        e.credit(a, 10_000, TxType.ADMIN, "t");
        String ref = "journal-" + UUID.randomUUID();
        PaymentService.pay(s, a, b, 1_000, 500, ref);
        TransactionJournal.flush();
        try (Stream<Path> files = Files.list(fr.eriniumgroup.skyzer.core.persistence.WorldPaths.of(s, "economy"))) {
            boolean pay = false, tax = false;
            for (Path f : (Iterable<Path>) files::iterator) {
                if (f.getFileName().toString().startsWith("transactions")) {
                    for (String l : Files.readAllLines(f)) {
                        if (l.contains(ref) && l.contains("\"PAY\"")) {
                            pay = true;
                        }
                        if (l.contains(ref) && l.contains("\"TAX\"")) {
                            tax = true;
                        }
                    }
                }
            }
            if (!pay || !tax) {
                h.fail("lignes PAY/TAX absentes du journal (pay=" + pay + ", tax=" + tax + ")");
            }
        } catch (IOException ex) {
            h.fail("lecture du journal : " + ex);
        }
        h.succeed();
    }

    private static net.minecraft.world.item.ItemStack stack(fr.eriniumgroup.skyzer.economy.Denomination d, int n) {
        return new net.minecraft.world.item.ItemStack(fr.eriniumgroup.skyzer.economy.EconomyContent.CURRENCY.get(d).get(), n);
    }

    @GameTest(template = "empty3x3x3")
    public static void valeurEtMonnaie(GameTestHelper h) {
        var D = fr.eriniumgroup.skyzer.economy.Denomination.class;
        if (fr.eriniumgroup.skyzer.economy.Currency.valueOf(stack(fr.eriniumgroup.skyzer.economy.Denomination.BILL_100, 3)) != 30_000) {
            h.fail("3 billets de 100");
        }
        if (fr.eriniumgroup.skyzer.economy.Currency.valueOf(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 64)) != 0) {
            h.fail("un diamant n'est pas de la monnaie");
        }
        var l = fr.eriniumgroup.skyzer.economy.Currency.change(116_510);
        if (l.stream().mapToLong(fr.eriniumgroup.skyzer.economy.Currency::valueOf).sum() != 116_510 || l.size() != 6) {
            h.fail("116,51 attendu en 6 piles : " + l.size());
        }
        if (fr.eriniumgroup.skyzer.economy.Currency.representable(5)) {
            h.fail("0,05 représentable");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void grosRetraitEnPilesDe64(GameTestHelper h) {
        var l = fr.eriniumgroup.skyzer.economy.Currency.change(100 * 100_000L);
        if (l.size() != 2 || l.get(0).getCount() != 64 || l.get(1).getCount() != 36) {
            h.fail("piles : " + l.size());
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void aucuneRecetteNeProduitDEclat(GameTestHelper h) {
        if (fr.eriniumgroup.skyzer.economy.CurrencyRecipeGuard.scan(h.getLevel().getServer()) != 0) {
            h.fail("une recette produit des Éclats");
        }
        h.succeed();
    }

    /** Une action de la Borne lit les valeurs une vingtaine de fois : elles ne sont vérifiées qu'à leur changement. */
    @GameTest(template = "empty3x3x3")
    public static void valeursDesCoupuresSansRecalcul(GameTestHelper h) {
        long[] v = fr.eriniumgroup.skyzer.economy.EconomyConfig.values();
        v[0] = -1; // ce que rend la méthode n'est pas partagé
        long t = System.nanoTime();
        for (int i = 0; i < 1000; i++) {
            v = fr.eriniumgroup.skyzer.economy.EconomyConfig.values();
        }
        long ms = (System.nanoTime() - t) / 1_000_000;
        h.assertTrue(v[0] > 0, "un appelant a changé les valeurs de tous");
        h.assertTrue(ms < 200, "mille lectures en " + ms + " ms");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void configIncoherenteRevientAuxDefauts(GameTestHelper h) {
        long[] bad = {10, 30, 40, 100, 500, 1_000, 5_000, 10_000, 50_000};
        if (!java.util.Arrays.equals(fr.eriniumgroup.skyzer.economy.EconomyConfig.valuesFrom(bad), fr.eriniumgroup.skyzer.economy.CurrencyMath.DEFAULT_VALUES)) {
            h.fail("valeurs incohérentes gardées");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void tagMonnaieContientLes9Objets(GameTestHelper h) {
        long n = fr.eriniumgroup.skyzer.economy.EconomyContent.CURRENCY.values().stream()
                .filter(o -> new net.minecraft.world.item.ItemStack(o.get()).is(fr.eriniumgroup.skyzer.economy.EconomyContent.CURRENCY_TAG)).count();
        if (n != 9) {
            h.fail("objets dans l'étiquette : " + n);
        }
        h.succeed();
    }
}
