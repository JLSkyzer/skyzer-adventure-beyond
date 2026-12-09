package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.progress.ReputationService;
import fr.eriniumgroup.skyzer.core.progress.ReputationTiers;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.shop.BuybackPricer;
import fr.eriniumgroup.skyzer.shop.CartLine;
import fr.eriniumgroup.skyzer.shop.ItemSink;
import fr.eriniumgroup.skyzer.shop.OrderChannel;
import fr.eriniumgroup.skyzer.shop.OrderRecord;
import fr.eriniumgroup.skyzer.shop.OrderStatus;
import fr.eriniumgroup.skyzer.shop.PlayerInventorySink;
import fr.eriniumgroup.skyzer.shop.PurchaseResult;
import fr.eriniumgroup.skyzer.shop.Reservation;
import fr.eriniumgroup.skyzer.shop.SaleResult;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.catalog.CatalogText;
import fr.eriniumgroup.skyzer.shop.catalog.ItemMatch;
import fr.eriniumgroup.skyzer.shop.catalog.RepRequirement;
import fr.eriniumgroup.skyzer.shop.catalog.ShopCatalog;
import fr.eriniumgroup.skyzer.shop.catalog.ShopQuery;
import fr.eriniumgroup.skyzer.shop.catalog.ShopSort;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Comptoir : service d'achat et de rachat (M4, tâche 2). Les acheteurs sont des UUID fictifs (sauf pour
 * {@link PlayerInventorySink}) et chaque test installe son propre catalogue par {@code reloadFrom}, sans toucher aux fichiers.
 * Les tests s'exécutent d'un seul bloc (aucune attente) : ils ne se marchent pas dessus.
 */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShopGameTests {

    private ShopGameTests() {}

    /** Receptacle de 9 cases ; {@code canAccept} simule sur une copie. */
    private static final class ContainerSink implements ItemSink {
        final SimpleContainer box = new SimpleContainer(9);

        @Override
        public boolean canAccept(List<ItemStack> stacks) {
            SimpleContainer copy = new SimpleContainer(9);
            for (int i = 0; i < 9; i++) {
                copy.setItem(i, box.getItem(i).copy());
            }
            for (ItemStack s : stacks) {
                if (!copy.addItem(s.copy()).isEmpty()) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public void accept(List<ItemStack> stacks) {
            stacks.forEach(s -> box.addItem(s.copy()));
        }

        int count(Item item) {
            int n = 0;
            for (int i = 0; i < 9; i++) {
                if (box.getItem(i).is(item)) {
                    n += box.getItem(i).getCount();
                }
            }
            return n;
        }

        void fillWithStone() {
            for (int i = 0; i < 9; i++) {
                box.setItem(i, new ItemStack(Items.STONE, 64));
            }
        }
    }

    private static Article art(String id, Item item, long buy, long sell, OptionalLong stock, OptionalInt daily,
                               Optional<RepRequirement> rep, boolean damaged, boolean enchanted) {
        return new Article(id, BuiltInRegistries.ITEM.getKey(item), Optional.empty(), ItemMatch.ID,
                buy < 0 ? OptionalLong.empty() : OptionalLong.of(buy), sell < 0 ? OptionalLong.empty() : OptionalLong.of(sell),
                stock, daily, rep, "test", 0, CatalogText.of(id, id), CatalogText.EMPTY, damaged, enchanted);
    }

    private static Article fer(String id, OptionalLong stock, OptionalInt daily) {
        return art(id, Items.IRON_INGOT, 250, 120, stock, daily, Optional.empty(), false, false);
    }

    private static ShopService shop(GameTestHelper h, Article... articles) {
        ShopService s = ShopService.get(h.getLevel().getServer());
        s.reloadFrom(new ShopCatalog(List.of(), List.of(articles)));
        return s;
    }

    private static EconomyService eco(GameTestHelper h) {
        return EconomyService.get(h.getLevel().getServer());
    }

    private static UUID richBuyer(GameTestHelper h, long cents) {
        UUID u = UUID.randomUUID();
        eco(h).credit(u, cents, TxType.ADMIN, "test");
        return u;
    }

    private static List<CartLine> cart(String id, int n) {
        return List.of(new CartLine(id, n));
    }

    @GameTest(template = "empty3x3x3")
    public static void achatDirectDebiteEtLivre(GameTestHelper h) {
        ShopService s = shop(h, fer("fer", OptionalLong.empty(), OptionalInt.empty()));
        UUID b = richBuyer(h, 100_000);
        ContainerSink sink = new ContainerSink();
        PurchaseResult r = s.purchase(b, cart("fer", 10), sink, OrderChannel.COMPTOIR);
        if (!r.ok()) {
            h.fail("achat refusé : " + r.message().getString());
        }
        if (eco(h).balance(b) != 100_000 - 2_500) {
            h.fail("solde " + eco(h).balance(b));
        }
        if (sink.count(Items.IRON_INGOT) != 10) {
            h.fail("objets livrés : " + sink.count(Items.IRON_INGOT));
        }
        List<OrderRecord> orders = s.orders(b, 0);
        if (orders.size() != 1 || orders.get(0).channel() != OrderChannel.COMPTOIR
                || orders.get(0).status() != OrderStatus.DELIVERED || orders.get(0).totalCents() != 2_500) {
            h.fail("historique : " + orders);
        }
        if (eco(h).history(b).get(0).type() != TxType.SHOP_BUY) {
            h.fail("type de transaction");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void achatRefuseSiSoldeInsuffisant(GameTestHelper h) {
        ShopService s = shop(h, fer("fer", OptionalLong.empty(), OptionalInt.empty()));
        UUID b = richBuyer(h, 1_000);
        ContainerSink sink = new ContainerSink();
        if (s.purchase(b, cart("fer", 10), sink, OrderChannel.COMPTOIR).ok()) {
            h.fail("achat accepté sans les fonds");
        }
        if (eco(h).balance(b) != 1_000 || sink.count(Items.IRON_INGOT) != 0) {
            h.fail("solde ou objets modifiés");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void achatRefuseSiInventairePlein(GameTestHelper h) {
        ShopService s = shop(h, fer("fer", OptionalLong.of(50), OptionalInt.empty()));
        UUID b = richBuyer(h, 100_000);
        ContainerSink sink = new ContainerSink();
        sink.fillWithStone();
        if (s.purchase(b, cart("fer", 10), sink, OrderChannel.COMPTOIR).ok()) {
            h.fail("achat accepté sans place");
        }
        if (eco(h).balance(b) != 100_000 || s.remainingStock(s.catalog().article("fer").orElseThrow()).getAsLong() != 50) {
            h.fail("solde ou stock modifié");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void achatEnCreatifNePerdRien(GameTestHelper h) {
        ShopService s = shop(h, fer("fer", OptionalLong.empty(), OptionalInt.empty()));
        ServerPlayer p = TestPlayers.join(h, "AcheteurCreatif");
        p.setGameMode(GameType.CREATIVE);
        p.getInventory().clearContent();
        for (int i = 0; i < p.getInventory().items.size(); i++) {
            p.getInventory().items.set(i, new ItemStack(Items.STONE, 64));
        }
        UUID b = p.getUUID();
        eco(h).credit(b, 100_000, TxType.ADMIN, "test");
        long before = eco(h).balance(b);
        PlayerInventorySink sink = new PlayerInventorySink(p);
        if (s.purchase(b, cart("fer", 10), sink, OrderChannel.COMPTOIR).ok()) {
            h.fail("achat accepté inventaire plein");
        }
        if (eco(h).balance(b) != before) {
            h.fail("argent débité");
        }
        for (ItemStack st : p.getInventory().items) {
            if (!st.is(Items.STONE) || st.getCount() != 64) {
                h.fail("inventaire modifié");
            }
        }
        // Une case libérée : l'achat passe, en créatif aussi, et l'objet est bien dans l'inventaire.
        p.getInventory().items.set(5, ItemStack.EMPTY);
        if (!s.purchase(b, cart("fer", 10), sink, OrderChannel.COMPTOIR).ok()) {
            h.fail("achat refusé avec une case libre");
        }
        int iron = 0;
        for (ItemStack st : p.getInventory().items) {
            if (st.is(Items.IRON_INGOT)) {
                iron += st.getCount();
            }
        }
        if (iron != 10 || !p.getAbilities().instabuild) {
            h.fail("lingots reçus " + iron + ", créatif restauré " + p.getAbilities().instabuild);
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void panierCumuleLesLignesDuMemeArticle(GameTestHelper h) {
        ShopService s = shop(h, fer("fer", OptionalLong.empty(), OptionalInt.of(64)));
        UUID b = richBuyer(h, 1_000_000);
        ContainerSink sink = new ContainerSink();
        List<CartLine> lines = List.of(new CartLine("fer", 40), new CartLine("fer", 40));
        if (s.purchase(b, lines, sink, OrderChannel.COMPTOIR).ok()) {
            h.fail("80 acceptés malgré la limite de 64");
        }
        if (eco(h).balance(b) != 1_000_000) {
            h.fail("argent débité");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void panierHorsBornesRefuse(GameTestHelper h) {
        ShopService s = shop(h, fer("fer", OptionalLong.empty(), OptionalInt.empty()));
        UUID b = richBuyer(h, 100_000_000);
        ContainerSink sink = new ContainerSink();
        List<List<CartLine>> bad = new ArrayList<>();
        bad.add(cart("fer", 0));
        bad.add(cart("fer", -5));
        bad.add(cart("fer", 5000));
        bad.add(cart("inconnu", 1));
        bad.add(List.of(new CartLine("fer", 1), new CartLine("inconnu", 1)));
        bad.add(List.of());
        List<CartLine> many = new ArrayList<>();
        for (int i = 0; i < 33; i++) {
            many.add(new CartLine("fer", 1));
        }
        bad.add(many);
        for (List<CartLine> l : bad) {
            if (s.purchase(b, l, sink, OrderChannel.COMPTOIR).ok()) {
                h.fail("panier hors bornes accepté : " + l);
            }
            if (s.quote(b, l, 0).ok()) {
                h.fail("devis accepté pour un panier hors bornes : " + l);
            }
        }
        if (eco(h).balance(b) != 100_000_000 || sink.count(Items.IRON_INGOT) != 0) {
            h.fail("argent ou objets modifiés");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void stockDecrementeEtEpuise(GameTestHelper h) {
        ShopService s = shop(h, fer("fer", OptionalLong.of(15), OptionalInt.empty()));
        Article a = s.catalog().article("fer").orElseThrow();
        UUID b = richBuyer(h, 100_000);
        ContainerSink sink = new ContainerSink();
        if (!s.purchase(b, cart("fer", 10), sink, OrderChannel.COMPTOIR).ok() || s.remainingStock(a).getAsLong() != 5) {
            h.fail("premier achat ou stock restant");
        }
        if (s.purchase(b, cart("fer", 10), sink, OrderChannel.COMPTOIR).ok()) {
            h.fail("achat accepté stock épuisé");
        }
        s.setStock("fer", OptionalLong.empty());
        if (s.remainingStock(a).isPresent()) {
            h.fail("stock illimité non pris en compte");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void limiteDuJourParJoueur(GameTestHelper h) {
        ShopService s = shop(h, fer("fer", OptionalLong.empty(), OptionalInt.of(16)));
        UUID a = richBuyer(h, 100_000), b = richBuyer(h, 100_000);
        ContainerSink sa = new ContainerSink(), sb = new ContainerSink();
        if (!s.purchase(a, cart("fer", 16), sa, OrderChannel.COMPTOIR).ok()) {
            h.fail("A : 16 refusés");
        }
        if (s.purchase(a, cart("fer", 1), sa, OrderChannel.COMPTOIR).ok()) {
            h.fail("A : 17e accepté");
        }
        if (!s.purchase(b, cart("fer", 16), sb, OrderChannel.COMPTOIR).ok()) {
            h.fail("B : 16 refusés (la limite est par joueur)");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void articleReserveInvisibleSousLePalier(GameTestHelper h) {
        long[] old = ReputationTiers.thresholds(SkyzerOrder.ETOILES);
        ReputationTiers.set(SkyzerOrder.ETOILES, new long[]{100});
        try {
            Article a = art("reserve", Items.IRON_INGOT, 250, 120, OptionalLong.empty(), OptionalInt.empty(),
                    Optional.of(new RepRequirement(SkyzerOrder.ETOILES, 1)), false, false);
            ShopService s = shop(h, a);
            UUID b = richBuyer(h, 100_000);
            ShopQuery q = new ShopQuery("", "", ShopSort.NAME, 0, false);
            if (s.query(b, q, "fr_fr").total() != 0) {
                h.fail("article réservé listé sous le palier");
            }
            if (s.purchase(b, cart("reserve", 1), new ContainerSink(), OrderChannel.COMPTOIR).ok()) {
                h.fail("achat accepté sous le palier");
            }
            ReputationService.get(h.getLevel().getServer()).add(b, SkyzerOrder.ETOILES, 100, "test");
            if (s.query(b, q, "fr_fr").total() != 1) {
                h.fail("article non listé au palier");
            }
            if (!s.purchase(b, cart("reserve", 1), new ContainerSink(), OrderChannel.COMPTOIR).ok()) {
                h.fail("achat refusé au palier");
            }
        } finally {
            ReputationTiers.set(SkyzerOrder.ETOILES, old);
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void rachatRefuseEndommageOuEnchanteSaufArticle(GameTestHelper h) {
        UUID u = UUID.randomUUID();
        ItemStack damaged = new ItemStack(Items.IRON_SWORD);
        damaged.setDamageValue(10);
        ItemStack enchanted = new ItemStack(Items.IRON_PICKAXE);
        enchanted.enchant(Enchantments.UNBREAKING, 1);

        ShopService s = shop(h, art("epee", Items.IRON_SWORD, 500, 300, OptionalLong.empty(), OptionalInt.empty(), Optional.empty(), false, false),
                art("pioche", Items.IRON_PICKAXE, 500, 300, OptionalLong.empty(), OptionalInt.empty(), Optional.empty(), false, false));
        SaleResult r1 = s.sell(u, List.of(damaged.copy()), 0, OrderChannel.COMPTOIR);
        SaleResult r2 = s.sell(u, List.of(enchanted.copy()), 0, OrderChannel.COMPTOIR);
        if (r1.rejected().size() != 1 || r1.creditedCents() != 0 || r2.rejected().size() != 1 || r2.creditedCents() != 0) {
            h.fail("objet endommagé ou enchanté racheté sans que l'article le prévoie");
        }
        s = shop(h, art("epee", Items.IRON_SWORD, 500, 300, OptionalLong.empty(), OptionalInt.empty(), Optional.empty(), true, false),
                art("pioche", Items.IRON_PICKAXE, 500, 300, OptionalLong.empty(), OptionalInt.empty(), Optional.empty(), false, true));
        SaleResult r3 = s.sell(u, List.of(damaged.copy()), 0, OrderChannel.COMPTOIR);
        SaleResult r4 = s.sell(u, List.of(enchanted.copy()), 0, OrderChannel.COMPTOIR);
        if (!r3.rejected().isEmpty() || r3.creditedCents() != 300 || !r4.rejected().isEmpty() || r4.creditedCents() != 300) {
            h.fail("objets refusés alors que l'article le prévoit : " + r3.creditedCents() + " / " + r4.creditedCents());
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void venteDirecteCrediteAuPrixDuPricer(GameTestHelper h) {
        ShopService s = shop(h, fer("fer", OptionalLong.empty(), OptionalInt.empty()));
        UUID u = UUID.randomUUID();
        ItemStack ten = new ItemStack(Items.IRON_INGOT, 10);
        SaleResult r = s.sell(u, List.of(ten.copy()), 0, OrderChannel.COMPTOIR);
        if (r.creditedCents() != 1_200 || eco(h).balance(u) != 1_200 || eco(h).history(u).get(0).type() != TxType.SHOP_SELL) {
            h.fail("crédit au prix du catalogue : " + r.creditedCents());
        }
        ShopService.setBuybackPricer(new BuybackPricer() {
            @Override
            public long quote(Article a, int count, long nowTick) {
                return a.sellPrice().orElse(0) * count / 2;
            }

            @Override
            public long commit(Article a, int count, long nowTick) {
                return quote(a, count, nowTick);
            }
        });
        try {
            SaleResult half = s.sell(u, List.of(ten.copy()), 0, OrderChannel.COMPTOIR);
            if (half.creditedCents() != 600 || eco(h).balance(u) != 1_800) {
                h.fail("crédit au prix du pricer : " + half.creditedCents());
            }
        } finally {
            ShopService.setBuybackPricer(null);
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void reservationPuisRemboursementRendTout(GameTestHelper h) {
        ShopService s = shop(h, fer("fer", OptionalLong.of(340), OptionalInt.of(10)));
        Article a = s.catalog().article("fer").orElseThrow();
        UUID b = richBuyer(h, 100_000);
        var res = s.reserve(b, cart("fer", 10), 400);
        if (res.left().isEmpty()) {
            h.fail("réservation refusée : " + res.right().map(c -> c.getString()).orElse("?"));
            return;
        }
        Reservation r = res.left().get();
        if (eco(h).balance(b) != 100_000 - 2_900 || s.remainingStock(a).getAsLong() != 330 || r.itemsCents() != 2_500 || r.feeCents() != 400) {
            h.fail("après réservation : solde " + eco(h).balance(b) + ", stock " + s.remainingStock(a));
        }
        if (s.purchase(b, cart("fer", 1), new ContainerSink(), OrderChannel.COMPTOIR).ok()) {
            h.fail("la limite du jour ne compte pas la réservation");
        }
        if (s.orders(b, 0).get(0).status() != OrderStatus.QUEUED) {
            h.fail("statut après réservation");
        }
        s.refund(r);
        if (eco(h).balance(b) != 100_000 || s.remainingStock(a).getAsLong() != 340) {
            h.fail("après remboursement : solde " + eco(h).balance(b) + ", stock " + s.remainingStock(a));
        }
        if (!s.purchase(b, cart("fer", 10), new ContainerSink(), OrderChannel.COMPTOIR).ok()) {
            h.fail("le compteur du jour n'a pas été remis");
        }
        h.succeed();
    }
}
