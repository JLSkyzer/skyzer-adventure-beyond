package fr.eriniumgroup.skyzer.gametest.exchange;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.contracts.profile.CosmeticService;
import fr.eriniumgroup.skyzer.exchange.trade.TradeEscrowData;
import fr.eriniumgroup.skyzer.exchange.trade.TradeService;
import fr.eriniumgroup.skyzer.exchange.trade.TradeSession;
import fr.eriniumgroup.skyzer.exchange.trade.TradeState;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

import static fr.eriniumgroup.skyzer.gametest.exchange.Exchanges.count;
import static fr.eriniumgroup.skyzer.gametest.exchange.Exchanges.fund;
import static fr.eriniumgroup.skyzer.gametest.exchange.Exchanges.money;
import static fr.eriniumgroup.skyzer.gametest.exchange.Exchanges.need;

/** Échange à distance (§9.1). Le verrou après modification dure 60 ticks : les validations attendent 70 ticks. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TradeGameTests {

    private static final int AFTER_LOCK = 70;

    private TradeGameTests() {}

    private static TradeSession open(GameTestHelper h, ServerPlayer a, ServerPlayer b) {
        TradeService trade = TradeService.get(a.server);
        TradeService.RequestResult result = trade.request(a, b);
        need(h, result == TradeService.RequestResult.SENT, "demande refusée : " + result);
        need(h, trade.accept(b, a), "acceptation refusée");
        return trade.sessionOf(a.getUUID()).orElseThrow();
    }

    private static void offer(ServerPlayer p, int slot, ItemStack stack) {
        p.containerMenu.getSlot(slot).set(stack);
    }

    private static boolean validate(ServerPlayer p, TradeSession s) {
        return TradeService.get(p.server).validate(p, s.revision());
    }

    private static String why(ServerPlayer a, ServerPlayer b, TradeSession s) {
        return "[close=" + s.closed() + " rev=" + s.revision() + " A=" + s.status(a.getUUID()) + " B="
                + s.status(b.getUUID()) + "]";
    }

    @GameTest(template = "empty3x3x3", batch = "m6trade_cadre")
    public static void cadreDuPartenaireDansLEtat(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, "TrdAF");
        ServerPlayer b = TestPlayers.join(h, "TrdBF");
        CosmeticService cosmetics = CosmeticService.get(a.server);
        cosmetics.setActiveFrame(a.getUUID(), null);
        cosmetics.unlock(b.getUUID(), "frame_etoiles");
        need(h, cosmetics.setActiveFrame(b.getUUID(), "frame_etoiles"), "cadre refusé");
        TradeSession s = open(h, a, b);
        JsonObject partner = s.lastSent(a.getUUID()).getAsJsonObject("partner").getAsJsonObject("avatar");
        JsonObject me = s.lastSent(a.getUUID()).getAsJsonObject("me").getAsJsonObject("avatar");
        need(h, "etoiles".equals(partner.get("frame").getAsString()), "cadre du partenaire : " + partner);
        need(h, partner.get("uuid").getAsString().equals(b.getUUID().toString().replace("-", "")), "uuid : " + partner);
        need(h, "none".equals(me.get("frame").getAsString()), "sans cadre : " + me);
        TradeService.get(a.server).cancelFor(a, TradeService.CancelReason.MANUAL);
        cosmetics.setActiveFrame(b.getUUID(), null);
        TestPlayers.leave(a);
        TestPlayers.leave(b);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6trade1")
    public static void echangeComplet(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, "TrdA1");
        ServerPlayer b = TestPlayers.join(h, "TrdB1");
        fund(h, a, 5_000);
        long balA = money(h, a), balB = money(h, b);
        TradeSession s = open(h, a, b);
        offer(a, 0, new ItemStack(Items.DIAMOND, 3));
        offer(b, 0, new ItemStack(Items.IRON_INGOT, 5));
        need(h, TradeService.get(a.server).setMoney(a, "10"), "montant refusé");
        h.runAfterDelay(AFTER_LOCK, () -> {
            need(h, validate(a, s) && validate(b, s) && validate(a, s) && validate(b, s), "validation refusée " + why(a, b, s));
            need(h, count(a, Items.IRON_INGOT) == 5 && count(a, Items.DIAMOND) == 0, "A n'a pas reçu le fer");
            need(h, count(b, Items.DIAMOND) == 3 && count(b, Items.IRON_INGOT) == 0, "B n'a pas reçu les diamants");
            need(h, money(h, a) == balA - 1_000 && money(h, b) == balB + 1_000, "argent mal déplacé");
            need(h, !TradeEscrowData.get(a.server).sessionIds().contains(s.id()), "garde non vidée");
            need(h, a.containerMenu == a.inventoryMenu && b.containerMenu == b.inventoryMenu, "menus ouverts");
            TestPlayers.leave(a);
            TestPlayers.leave(b);
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m6trade2")
    public static void modificationAnnuleLesValidations(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, "TrdA2");
        ServerPlayer b = TestPlayers.join(h, "TrdB2");
        TradeSession s = open(h, a, b);
        offer(a, 0, new ItemStack(Items.DIAMOND, 3));
        h.runAfterDelay(AFTER_LOCK, () -> {
            need(h, validate(a, s) && validate(b, s), "validation refusée " + why(a, b, s));
            int seen = s.revision();
            // Maj-clic : la pile quitte la garde sans passer par setItem.
            b.containerMenu.clicked(24, 0, ClickType.PICKUP, b);
            a.containerMenu.clicked(0, 0, ClickType.QUICK_MOVE, a);
            need(h, s.status(a.getUUID()) == TradeState.Status.EDITING
                    && s.status(b.getUUID()) == TradeState.Status.EDITING, "validations conservées");
            need(h, !TradeService.get(a.server).validate(b, seen), "ancienne offre acceptée");
            need(h, !validate(b, s), "validation pendant le verrou");
            TradeService.get(a.server).cancelFor(a, TradeService.CancelReason.MANUAL);
            need(h, count(a, Items.DIAMOND) == 3, "diamants non rendus");
            TestPlayers.leave(a);
            TestPlayers.leave(b);
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m6trade3")
    public static void fermetureAvecObjetEnMain(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, "TrdA3");
        ServerPlayer b = TestPlayers.join(h, "TrdB3");
        TradeSession s = open(h, a, b);
        offer(a, 0, new ItemStack(Items.DIAMOND, 3));
        offer(a, 1, new ItemStack(Items.EMERALD, 2));
        a.containerMenu.clicked(1, 0, ClickType.PICKUP, a);
        a.closeContainer();
        need(h, s.closed(), "échange toujours ouvert");
        need(h, count(a, Items.DIAMOND) == 3 && count(a, Items.EMERALD) == 2, "objets perdus ou dupliqués");
        need(h, b.containerMenu == b.inventoryMenu, "menu de l'autre resté ouvert");
        TestPlayers.leave(a);
        TestPlayers.leave(b);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6trade4")
    public static void deconnexionRendLesObjets(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, "TrdA4");
        ServerPlayer b = TestPlayers.join(h, "TrdB4");
        TradeSession s = open(h, a, b);
        offer(a, 0, new ItemStack(Items.DIAMOND, 3));
        offer(b, 0, new ItemStack(Items.IRON_INGOT, 5));
        TestPlayers.leave(a);
        need(h, s.closed(), "échange toujours ouvert");
        need(h, count(a, Items.DIAMOND) == 3, "diamants non rendus au déconnecté");
        need(h, count(b, Items.IRON_INGOT) == 5, "fer non rendu");
        // Le fichier du joueur porte la marque : une garde réapparue après un arrêt brutal n'est pas redonnée.
        TradeEscrowData data = TradeEscrowData.get(b.server);
        data.items(s.id(), a.getUUID()).set(0, new ItemStack(Items.DIAMOND, 3));
        data.setDirty();
        int before = MailService.get(b.server).inbox(a.getUUID()).size();
        TradeService.get(b.server).recover();
        need(h, MailService.get(b.server).inbox(a.getUUID()).size() == before, "objets rendus deux fois");
        need(h, !data.sessionIds().contains(s.id()), "garde non vidée");
        TestPlayers.leave(b);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6trade5")
    public static void mortEnvoieAuCourrier(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, "TrdA5");
        ServerPlayer b = TestPlayers.join(h, "TrdB5");
        open(h, a, b);
        offer(a, 0, new ItemStack(Items.DIAMOND, 3));
        a.kill();
        MailService mail = MailService.get(b.server);
        need(h, mail.inbox(a.getUUID()).stream().anyMatch(m -> m.kind() == MailKind.SYSTEM
                && m.items().stream().anyMatch(i -> i.is(Items.DIAMOND) && i.getCount() == 3)), "courrier absent");
        need(h, TradeService.get(b.server).sessionOf(b.getUUID()).isEmpty(), "échange toujours ouvert");
        TestPlayers.leave(a);
        TestPlayers.leave(b);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6trade6")
    public static void montantSuperieurAuSoldeRefuse(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, "TrdA6");
        ServerPlayer b = TestPlayers.join(h, "TrdB6");
        TradeSession s = open(h, a, b);
        long balance = money(h, a);
        need(h, !TradeService.get(a.server).setMoney(a, Long.toString(balance / 100 + 1)), "montant accepté");
        need(h, s.money(a.getUUID()) == 0, "montant retenu");
        need(h, !TradeService.get(a.server).setMoney(a, "-5"), "montant négatif accepté");
        TradeService.get(a.server).cancelFor(a, TradeService.CancelReason.MANUAL);
        TestPlayers.leave(a);
        TestPlayers.leave(b);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6trade7")
    public static void gardeRestanteRenduePapierALaReprise(GameTestHelper h) {
        UUID session = UUID.randomUUID(), owner = UUID.randomUUID();
        TradeEscrowData data = TradeEscrowData.get(h.getLevel().getServer());
        data.items(session, owner).set(0, new ItemStack(Items.PAPER, 7));
        data.setDirty();
        TradeService.get(h.getLevel().getServer()).recover();
        TradeService.get(h.getLevel().getServer()).recover();
        var inbox = MailService.get(h.getLevel().getServer()).inbox(owner);
        need(h, inbox.size() == 1 && inbox.get(0).items().get(0).getCount() == 7, "courrier : " + inbox.size());
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6trade8")
    public static void fauxJoueurNePeutPasDemander(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, "TrdA8");
        var fake = FakePlayerFactory.getMinecraft(h.getLevel());
        need(h, TradeService.get(a.server).request(fake, a) == TradeService.RequestResult.FAKE, "faux joueur accepté");
        need(h, TradeService.get(a.server).request(a, a) == TradeService.RequestResult.SELF, "échange avec soi");
        TestPlayers.leave(a);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6trade9")
    public static void changementEnvoyeEnPatch(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, "TrdA9");
        ServerPlayer b = TestPlayers.join(h, "TrdB9");
        TradeSession s = open(h, a, b);
        int before = s.patchCount();
        offer(a, 0, new ItemStack(Items.DIAMOND));
        need(h, s.patchCount() > before, "aucune différence envoyée");
        var patch = s.lastPatch(b.getUUID());
        need(h, patch != null && patch.has("rev") && !patch.has("partnerName"), "différence : " + patch);
        TradeService.get(a.server).cancelFor(a, TradeService.CancelReason.MANUAL);
        TestPlayers.leave(a);
        TestPlayers.leave(b);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6trade10")
    public static void repriseApresEchangeConclu(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, "TrdA10");
        ServerPlayer b = TestPlayers.join(h, "TrdB10");
        TradeSession s = open(h, a, b);
        offer(a, 0, new ItemStack(Items.DIAMOND, 3));
        offer(b, 0, new ItemStack(Items.IRON_INGOT, 5));
        h.runAfterDelay(AFTER_LOCK, () -> {
            need(h, validate(a, s) && validate(b, s) && validate(a, s) && validate(b, s), "validation refusée " + why(a, b, s));
            TestPlayers.leave(a); // le fichier de A porte « conclu », pas celui de B
            TradeEscrowData data = TradeEscrowData.get(b.server);
            data.items(s.id(), a.getUUID()).set(0, new ItemStack(Items.DIAMOND, 3));
            data.items(s.id(), b.getUUID()).set(0, new ItemStack(Items.IRON_INGOT, 5));
            data.setDirty();
            MailService mail = MailService.get(b.server);
            int beforeA = mail.inbox(a.getUUID()).size(), beforeB = mail.inbox(b.getUUID()).size();
            TradeService.get(b.server).recover();
            need(h, mail.inbox(a.getUUID()).size() == beforeA, "A reçoit encore quelque chose");
            var inbox = mail.inbox(b.getUUID());
            need(h, inbox.size() == beforeB + 1 && inbox.stream().anyMatch(m -> m.items().size() == 1
                    && m.items().get(0).is(Items.DIAMOND) && m.items().get(0).getCount() == 3), "part de B : " + inbox);
            TestPlayers.leave(b);
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m6trade11")
    public static void repriseNeRedonneQueLeSurplus(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, "TrdA11");
        ServerPlayer b = TestPlayers.join(h, "TrdB11");
        TradeSession s = open(h, a, b);
        offer(a, 0, new ItemStack(Items.DIAMOND, 3));
        offer(a, 1, new ItemStack(Items.EMERALD, 2));
        for (int i = 1; i < 36; i++) {
            a.getInventory().items.set(i, new ItemStack(Items.STONE, 64));
        }
        TestPlayers.leave(a);
        need(h, count(a, Items.DIAMOND) == 3 && count(a, Items.EMERALD) == 0, "une seule case libre attendue");
        TradeEscrowData data = TradeEscrowData.get(b.server);
        data.items(s.id(), a.getUUID()).set(0, new ItemStack(Items.DIAMOND, 3));
        data.items(s.id(), a.getUUID()).set(1, new ItemStack(Items.EMERALD, 2));
        data.setDirty();
        MailService mail = MailService.get(b.server);
        var before = mail.inbox(a.getUUID()).stream().map(m -> m.id()).toList();
        TradeService.get(b.server).recover();
        var added = mail.inbox(a.getUUID()).stream().filter(m -> !before.contains(m.id())).toList();
        need(h, added.size() == 1 && added.get(0).items().size() == 1 && added.get(0).items().get(0).is(Items.EMERALD),
                "repris : " + added);
        TestPlayers.leave(b);
        h.succeed();
    }
}
