package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.market.LivingMarket;
import fr.eriniumgroup.skyzer.market.MarketConfig;
import fr.eriniumgroup.skyzer.market.MarketSetup;
import fr.eriniumgroup.skyzer.shop.CartLine;
import fr.eriniumgroup.skyzer.shop.ItemSink;
import fr.eriniumgroup.skyzer.shop.OrderChannel;
import fr.eriniumgroup.skyzer.shop.PurchaseResult;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.catalog.ArticleMarket;
import fr.eriniumgroup.skyzer.shop.catalog.CatalogText;
import fr.eriniumgroup.skyzer.shop.catalog.ItemMatch;
import fr.eriniumgroup.skyzer.shop.catalog.ShopCatalog;
import fr.eriniumgroup.skyzer.shop.web.CatalogJson;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Marché vivant branché sur le Comptoir (M5). Chaque test installe le marché, travaille d'un seul bloc dans son propre
 * lot et revient au prix fixe : les autres tests n'en voient rien.
 */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MarketGameTests {

    private static final long T0 = 1_000_000L;

    private MarketGameTests() {}

    private static void need(GameTestHelper h, boolean cond, String msg) {
        if (!cond) {
            h.fail(msg);
        }
    }

    private static Article fer(Optional<ArticleMarket> market) {
        return new Article("fer", BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT), Optional.empty(), ItemMatch.ID,
                OptionalLong.of(250), OptionalLong.of(200), OptionalLong.empty(), OptionalInt.empty(), Optional.empty(),
                "test", 0, CatalogText.of("fer", "fer"), CatalogText.EMPTY, false, false, market);
    }

    private static MinecraftServer server(GameTestHelper h) {
        return h.getLevel().getServer();
    }

    private static ShopService setup(GameTestHelper h, Article a) {
        ShopService shop = ShopService.get(server(h));
        shop.resetStateForTests();
        shop.reloadFrom(new ShopCatalog(List.of(), List.of(a)));
        LivingMarket.get(server(h)).resetForTests();
        MarketSetup.install(server(h));
        return shop;
    }

    private static void cleanup(GameTestHelper h) {
        MarketSetup.uninstall();
        LivingMarket.get(server(h)).resetForTests();
    }

    private static List<ItemStack> iron(int n) {
        List<ItemStack> out = new ArrayList<>();
        for (int left = n; left > 0; left -= 64) {
            out.add(new ItemStack(Items.IRON_INGOT, Math.min(64, left)));
        }
        return out;
    }

    private static long sellIron(GameTestHelper h, UUID seller, int n, long now) {
        ShopService.get(server(h)).sell(seller, iron(n), now, OrderChannel.TERMINAL);
        return EconomyService.get(server(h)).balance(seller);
    }

    @GameTest(template = "empty3x3x3", batch = "marketBaisse")
    public static void venteMassiveBaissePuisRemonte(GameTestHelper h) {
        ShopService shop = setup(h, fer(Optional.empty()));
        try {
            Article a = shop.catalog().article("fer").orElseThrow();
            long hour = MarketConfig.marketHourTicks();
            long paid = sellIron(h, UUID.randomUUID(), 1000, T0);
            need(h, Math.abs(paid - 138_629) <= 30, "1 000 fer, chacun à son prix : " + paid);
            LivingMarket m = LivingMarket.get(server(h));
            need(h, m.multiplierBp(a, T0) == 5000, "multiplicateur après la vente : " + m.multiplierBp(a, T0));
            need(h, m.quote(a, 1, T0) == 99, "prix unitaire après la vente : " + m.quote(a, 1, T0));
            need(h, m.multiplierBp(a, T0 + 12 * hour) == 6000, "remontée à 12 h");
            need(h, m.quote(a, 1, T0 + 12 * hour) == 120, "prix à 12 h");
            need(h, m.multiplierBp(a, T0 + 16 * hour) == 10000, "retour au prix de base à 16 h");
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    private static UUID rich(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        EconomyService.get(server(h)).credit(id, 1_000_000_000L, TxType.ADMIN, "essai");
        return id;
    }

    private static final class Bag implements ItemSink {
        private final List<ItemStack> goods = new ArrayList<>();

        @Override
        public boolean canAccept(List<ItemStack> stacks) {
            return true;
        }

        @Override
        public void accept(List<ItemStack> stacks) {
            goods.addAll(stacks);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "marketAchat")
    public static void prixDAchatMonteEtSePaieCommeLeDevis(GameTestHelper h) {
        ShopService shop = setup(h, fer(Optional.empty()));
        try {
            Article a = shop.catalog().article("fer").orElseThrow();
            long now = server(h).overworld().getGameTime();
            sellIron(h, UUID.randomUUID(), 4000, now);
            need(h, shop.buyUnitPrice(a, now) == 250, "vendre ne change pas le prix d'achat : " + shop.buyUnitPrice(a, now));
            UUID buyer = rich(h);
            List<CartLine> cart = List.of(new CartLine("fer", 1000));
            long quoted = shop.quote(buyer, cart, 0).itemsCents();
            long before = EconomyService.get(server(h)).balance(buyer);
            PurchaseResult r = shop.purchase(buyer, cart, new Bag(), OrderChannel.COMPTOIR);
            long paid = before - EconomyService.get(server(h)).balance(buyer);
            // 250 × 1000 × 1,5 : le prix va de 100 % à 200 %
            need(h, r.ok() && paid == quoted && Math.abs(paid - 374_875) <= 20, "devis " + quoted + ", payé " + paid);
            need(h, shop.buyUnitPrice(a, now) == 500, "le suivant coûte le double : " + shop.buyUnitPrice(a, now));
            var card = CatalogJson.card(a, shop, buyer, "fr_fr", now);
            need(h, "up".equals(card.get("buyTrend").getAsString()) && card.get("base").getAsLong() == 250, "carte : " + card);
            LivingMarket back = LivingMarket.load(LivingMarket.get(server(h)).save(new net.minecraft.nbt.CompoundTag()));
            need(h, back.buyQuote(a, 1, now) == 500, "le cours d'achat survit à un redémarrage");
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    /** Vider le Comptoir puis tout revendre, encore et encore : chaque tour perd de l'argent. */
    @GameTest(template = "empty3x3x3", batch = "marketBoucle")
    public static void acheterPuisRevendrePerdToujours(GameTestHelper h) {
        Article same = new Article("fer", BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT), Optional.empty(), ItemMatch.ID,
                OptionalLong.of(200), OptionalLong.of(200), OptionalLong.empty(), OptionalInt.empty(), Optional.empty(),
                "test", 0, CatalogText.of("fer", "fer"), CatalogText.EMPTY, false, false, Optional.empty());
        ShopService shop = setup(h, same);
        try {
            UUID player = rich(h);
            EconomyService eco = EconomyService.get(server(h));
            long now = server(h).overworld().getGameTime();
            for (int n : new int[] {1, 1, 64, 1000, 4096, 4096}) {
                long before = eco.balance(player);
                Bag bag = new Bag();
                need(h, shop.purchase(player, List.of(new CartLine("fer", n)), bag, OrderChannel.COMPTOIR).ok(), "achat de " + n);
                shop.sell(player, bag.goods, now, OrderChannel.COMPTOIR);
                need(h, eco.balance(player) < before, n + " achetés puis revendus : " + before + " -> " + eco.balance(player));
            }
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "marketAnnule")
    public static void commandeAnnuleeEffaceSonEffet(GameTestHelper h) {
        ShopService shop = setup(h, fer(Optional.empty()));
        try {
            Article a = shop.catalog().article("fer").orElseThrow();
            long now = server(h).overworld().getGameTime();
            UUID one = rich(h), two = rich(h);
            long start = EconomyService.get(server(h)).balance(one);
            var first = shop.reserve(one, List.of(new CartLine("fer", 2000)), 400).left().orElseThrow();
            var second = shop.reserve(two, List.of(new CartLine("fer", 1000)), 400).left().orElseThrow();
            need(h, shop.buyUnitPrice(a, now) == 1000, "3 000 achetés : " + shop.buyUnitPrice(a, now));
            shop.refund(first);
            need(h, EconomyService.get(server(h)).balance(one) == start, "tout est rendu");
            need(h, shop.buyUnitPrice(a, now) == 500, "il ne reste que les 1 000 du second : " + shop.buyUnitPrice(a, now));
            shop.refund(second);
            need(h, shop.buyUnitPrice(a, now) == 250, "plus aucun effet : " + shop.buyUnitPrice(a, now));
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "marketTendance")
    public static void tendanceDansLaPageDuComptoir(GameTestHelper h) {
        ShopService shop = setup(h, fer(Optional.empty()));
        try {
            sellIron(h, UUID.randomUUID(), 1000, T0);
            Article a = shop.catalog().article("fer").orElseThrow();
            String t = CatalogJson.card(a, shop, UUID.randomUUID(), "fr_fr", T0).get("trend").getAsString();
            need(h, "down".equals(t), "tendance attendue en baisse : " + t);
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "marketDesactive")
    public static void marketDesactiveParArticle(GameTestHelper h) {
        setup(h, fer(Optional.of(new ArticleMarket(OptionalLong.empty(), OptionalInt.empty(), OptionalInt.empty(), true))));
        try {
            need(h, sellIron(h, UUID.randomUUID(), 1000, T0) == 200_000, "prix fixe quand le marché est désactivé");
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "marketCommande")
    public static void commandeMarketAfficheLHistorique(GameTestHelper h) {
        setup(h, fer(Optional.empty()));
        try {
            MinecraftServer server = server(h);
            long now = server.overworld().getGameTime();
            sellIron(h, UUID.randomUUID(), 1000, now);
            LivingMarket.get(server).snapshotPass(now);
            List<String> out = new ArrayList<>();
            CommandSourceStack src = server.createCommandSourceStack().withSource(new CommandSource() {
                @Override
                public void sendSystemMessage(Component c) {
                    out.add(c.getString());
                    if (c.getContents() instanceof TranslatableContents tc) {
                        for (Object arg : tc.getArgs()) {
                            out.add(String.valueOf(arg));
                        }
                    }
                }

                @Override
                public boolean acceptsSuccess() {
                    return true;
                }

                @Override
                public boolean acceptsFailure() {
                    return true;
                }

                @Override
                public boolean shouldInformAdmins() {
                    return false;
                }
            });
            server.getCommands().performPrefixedCommand(src, "skz market minecraft:iron_ingot");
            need(h, out.stream().anyMatch(s -> s.contains("50 %")), "sortie de /skz market : " + out);
            h.succeed();
        } finally {
            cleanup(h);
        }
    }
}
