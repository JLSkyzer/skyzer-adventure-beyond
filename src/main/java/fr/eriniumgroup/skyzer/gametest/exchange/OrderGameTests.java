package fr.eriniumgroup.skyzer.gametest.exchange;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.economy.EconomyContent;
import fr.eriniumgroup.skyzer.exchange.order.BuyOrder;
import fr.eriniumgroup.skyzer.exchange.order.OrderData;
import fr.eriniumgroup.skyzer.exchange.order.OrderService;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import fr.eriniumgroup.skyzer.web.packet.C2SWebAction;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import static fr.eriniumgroup.skyzer.gametest.exchange.Exchanges.count;
import static fr.eriniumgroup.skyzer.gametest.exchange.Exchanges.fund;
import static fr.eriniumgroup.skyzer.gametest.exchange.Exchanges.money;
import static fr.eriniumgroup.skyzer.gametest.exchange.Exchanges.need;

/** Ordres d'achat (§9.3). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OrderGameTests {

    private OrderGameTests() {}

    private static BuyOrder create(GameTestHelper h, ServerPlayer buyer, int quantity, long unit) {
        fund(h, buyer, quantity * unit);
        OrderService.Result r = OrderService.create(buyer, new ItemStack(Items.IRON_INGOT), false, quantity, unit);
        need(h, r == OrderService.Result.OK, "création : " + r);
        return OrderData.get(buyer.server).all().stream().filter(o -> o.buyer().equals(buyer.getUUID()))
                .reduce((first, second) -> second).orElseThrow();
    }

    @GameTest(template = "empty3x3x3", batch = "m6order1")
    public static void honoreEnPartiePuisAnnule(GameTestHelper h) {
        ServerPlayer buyer = TestPlayers.join(h, "OrdB1");
        ServerPlayer seller = TestPlayers.join(h, "OrdS1");
        long start = money(h, buyer);
        BuyOrder o = create(h, buyer, 100, 5);
        need(h, money(h, buyer) == start, "argent non bloqué");
        seller.getInventory().add(new ItemStack(Items.IRON_INGOT, 40));
        long before = money(h, seller);
        need(h, OrderService.fill(seller, o.id(), 30) == OrderService.Result.OK, "livraison refusée");
        need(h, OrderService.fill(seller, o.id(), 10) == OrderService.Result.OK, "seconde livraison refusée");
        need(h, count(seller, Items.IRON_INGOT) == 0 && money(h, seller) == before + 200, "vendeur");
        var orderMails = MailService.get(buyer.server).inbox(buyer.getUUID()).stream()
                .filter(m -> m.kind() == MailKind.ORDER).toList();
        need(h, orderMails.size() == 1 && orderMails.get(0).items().stream().mapToInt(ItemStack::getCount).sum() == 40,
                "courrier groupé : " + orderMails.size());
        need(h, OrderData.get(buyer.server).get(o.id()).remaining() == 60, "reste");
        need(h, OrderService.cancel(seller, o.id()) == OrderService.Result.BAD_REQUEST, "annulé par un autre");
        need(h, OrderService.cancel(buyer, o.id()) == OrderService.Result.OK, "annulation refusée");
        need(h, money(h, buyer) == start + 300, "remboursement");
        need(h, OrderService.cancel(buyer, o.id()) == OrderService.Result.NOT_FOUND, "remboursé deux fois");
        TestPlayers.leave(buyer);
        TestPlayers.leave(seller);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6order2")
    public static void quantiteBorneeEtPasSonPropreOrdre(GameTestHelper h) {
        ServerPlayer buyer = TestPlayers.join(h, "OrdB2");
        ServerPlayer seller = TestPlayers.join(h, "OrdS2");
        BuyOrder o = create(h, buyer, 5, 10);
        buyer.getInventory().add(new ItemStack(Items.IRON_INGOT, 20));
        need(h, OrderService.fill(buyer, o.id(), 5) == OrderService.Result.OWN_ORDER, "propre ordre honoré");
        seller.getInventory().add(new ItemStack(Items.IRON_INGOT, 20));
        need(h, OrderService.fill(seller, o.id(), 0) == OrderService.Result.BAD_REQUEST, "quantité nulle");
        need(h, OrderService.fill(seller, o.id(), Integer.MAX_VALUE) == OrderService.Result.OK, "livraison refusée");
        need(h, count(seller, Items.IRON_INGOT) == 15, "plus que le reste a été pris");
        need(h, OrderData.get(buyer.server).get(o.id()) == null, "ordre rempli toujours là");
        need(h, OrderService.fill(seller, o.id(), 5) == OrderService.Result.NOT_FOUND, "livré deux fois");
        TestPlayers.leave(buyer);
        TestPlayers.leave(seller);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6order3")
    public static void expirationRembourseUneFois(GameTestHelper h) {
        ServerPlayer buyer = TestPlayers.join(h, "OrdB3");
        long start = money(h, buyer);
        BuyOrder o = create(h, buyer, 10, 10);
        OrderService.expire(buyer.server, o.expiresAt());
        OrderService.expire(buyer.server, o.expiresAt());
        need(h, money(h, buyer) == start + 100, "remboursement");
        need(h, OrderData.get(buyer.server).get(o.id()) == null, "ordre toujours là");
        TestPlayers.leave(buyer);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6order4")
    public static void fauxJoueurRefuseEtFondsManquants(GameTestHelper h) {
        ServerPlayer buyer = TestPlayers.join(h, "OrdB4");
        var fake = FakePlayerFactory.getMinecraft(h.getLevel());
        need(h, OrderService.create(fake, new ItemStack(Items.IRON_INGOT), false, 1, 1)
                == OrderService.Result.BAD_REQUEST, "faux joueur");
        need(h, OrderService.create(buyer, new ItemStack(Items.IRON_INGOT), false, 100_000, 1_000_000_000L)
                == OrderService.Result.NO_FUNDS, "ordre sans argent");
        need(h, OrderService.create(buyer, new ItemStack(Items.IRON_INGOT), false, -1, 5)
                == OrderService.Result.BAD_REQUEST, "quantité négative");
        TestPlayers.leave(buyer);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6order5")
    public static void borneOuvreLesOrdres(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "OrdB5");
        BlockPos at = new BlockPos(1, 2, 0);
        h.setBlock(at, EconomyContent.BORNE.get());
        WebNet.open(p, "borne", new com.google.gson.JsonObject(), h.absolutePos(at));
        WebActionRouter.dispatch(p, new C2SWebAction("borne", "open_orders", "{}"));
        need(h, WebSessions.current(p).orElse("").equals("orders"), "écran : " + WebSessions.current(p));
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6order6")
    public static void potionExigeLeModeleExact(GameTestHelper h) {
        ServerPlayer buyer = TestPlayers.join(h, "OrdB6");
        long start = money(h, buyer);
        need(h, OrderService.create(buyer, new ItemStack(Items.POTION), false, 1, 5)
                == OrderService.Result.NEEDS_EXACT, "ordre de potion par identifiant");
        need(h, OrderService.create(buyer, new ItemStack(Items.ENCHANTED_BOOK), false, 1, 5)
                == OrderService.Result.NEEDS_EXACT, "ordre de livre sans modèle exact");
        need(h, money(h, buyer) == start, "argent bloqué");
        TestPlayers.leave(buyer);
        h.succeed();
    }
}
