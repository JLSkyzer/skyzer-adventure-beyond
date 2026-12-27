package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.catalog.CatalogText;
import fr.eriniumgroup.skyzer.shop.catalog.ItemMatch;
import fr.eriniumgroup.skyzer.shop.catalog.ShopCatalog;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.messenger.MessengerContent;
import fr.eriniumgroup.skyzer.messenger.terminal.AbstractTerminalBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.WishFeed;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlock;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlockEntity;
import net.minecraftforge.registries.ForgeRegistries;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.craft.Card;
import fr.eriniumgroup.skyzer.warehouse.craft.Cause;
import fr.eriniumgroup.skyzer.warehouse.craft.CouplerBlock;
import fr.eriniumgroup.skyzer.warehouse.craft.Order;
import fr.eriniumgroup.skyzer.warehouse.craft.OutputBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.RecipeCardItem;
import fr.eriniumgroup.skyzer.warehouse.craft.smart.Planner;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.EAST;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.MIDDLE;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.WEST;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.be;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.facing;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.inRacks;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.lane;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.need;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.svc;

/** L'Entrepôt trouve tout seul (M26, S8.4, S8.5) : chemins, recalcul, minimums, interdits. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WarehousePlanGameTests {

    private static final ItemKey LOG = key(Items.OAK_LOG), PLANKS = key(Items.OAK_PLANKS), STICK = key(Items.STICK), IRON = key(Items.IRON_INGOT), RAW = key(Items.RAW_IRON),
            COAL = key(Items.COAL), PICKAXE = key(Items.IRON_PICKAXE), BIRCH = key(Items.BIRCH_PLANKS), GLASS = key(Items.GLASS), SAND = key(Items.SAND);
    private static final BlockPos A = new BlockPos(7, 1, 3), OUT = new BlockPos(8, 1, 3), STATION = new BlockPos(6, 1, 3), STOCK = new BlockPos(1, 1, 1);

    private WarehousePlanGameTests() {}

    private static ItemKey key(Item i) {
        return ItemKey.of(new ItemStack(i));
    }

    /** Une Station de craft, un haut fourneau derrière son Coupleur et un Terminal de dépôt, côte à côte. */
    private static OutputBlockEntity workshop(GameTestHelper h) {
        lane(h);
        h.setBlock(STATION, facing(WarehouseContent.CRAFT_STATION.get(), Direction.NORTH));
        h.setBlock(A.south(), Blocks.BLAST_FURNACE);
        h.setBlock(A, facing(WarehouseContent.COUPLER.get(), Direction.NORTH).setValue(CouplerBlock.TO, Direction.SOUTH));
        h.setBlock(OUT, facing(WarehouseContent.OUTPUT.get(), Direction.NORTH));
        return be(h, OUT);
    }

    private static void stock(GameTestHelper h, int slot, ItemKey k, int n) {
        RackBlockEntity r = be(h, STOCK.east(slot / 3));
        need(h, r.handInsert(slot % 3, k, n) == n, "remplissage de " + k);
    }

    private static WarehouseNet net(GameTestHelper h) {
        return svc(h).net(be(h, MIDDLE));
    }

    private static List<Order> orders(GameTestHelper h) {
        return svc(h).orders(net(h));
    }

    private static String running(GameTestHelper h) {
        return "en cours : " + orders(h).stream().map(o -> o.card.result().key() + " " + o.made + "/" + o.wanted() + " " + o.cause).toList();
    }

    private static long carried(GameTestHelper h, ItemKey k) {
        return svc(h).porter(be(h, WEST).storeId()).cargo.getOrDefault(k, 0L) + svc(h).porter(be(h, EAST).storeId()).cargo.getOrDefault(k, 0L);
    }

    private static long all(GameTestHelper h, ItemKey k) {
        return inRacks(h, k) + carried(h, k) + net(h).works.stream().mapToLong(w -> w.inside(k)).sum() + net(h).outputs.stream().mapToLong(o -> Bins.count(o.bin(), k)).sum();
    }

    private static void ask(GameTestHelper h, ServerPlayer p, ItemKey k, long n, List<WarehouseService.Asked> answers) {
        svc(h).make(p, be(h, MIDDLE), k, n).thenAccept(answers::add);
    }

    /** Critère 85 en petit : une pioche demandée d'un clic. Bûches, planches, bâtons, minerai fondu : quatre étapes, deux machines. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 9000)
    public static void warehouse_finds_the_way_to_a_pickaxe(GameTestHelper h) {
        OutputBlockEntity out = workshop(h);
        ServerPlayer p = TestPlayers.join(h, "wh_pioche");
        stock(h, 0, LOG, 10);
        stock(h, 1, RAW, 10);
        stock(h, 2, COAL, 16);
        List<WarehouseService.Asked> said = new java.util.ArrayList<>();
        h.startSequence().thenIdle(5).thenExecute(() -> ask(h, p, PICKAXE, 2, said))
                .thenWaitUntil(() -> h.assertTrue(!said.isEmpty(), "calcul en cours"))
                .thenExecute(() -> {
                    need(h, said.get(0).count() == 2, "refus : " + said.get(0).message().getString());
                    need(h, orders(h).size() == 4 && orders(h).stream().filter(o -> o.group == null).count() == 1, "étapes : " + running(h));
                })
                .thenWaitUntil(() -> h.assertTrue(orders(h).isEmpty(), running(h)))
                .thenExecute(() -> {
                    need(h, Bins.count(out.bin(), PICKAXE) == 2, "au Terminal : " + Bins.count(out.bin(), PICKAXE));
                    // les étapes se rangent dans les racks, jamais au Terminal
                    need(h, Bins.count(out.bin(), STICK) + Bins.count(out.bin(), PLANKS) + Bins.count(out.bin(), IRON) == 0, "une étape est au Terminal");
                    need(h, all(h, RAW) + all(h, IRON) == 4, "fer : " + all(h, RAW) + " et " + all(h, IRON));
                    // chaque bûche fait 4 planches, deux planches 4 bâtons
                    need(h, 4 * all(h, LOG) + all(h, PLANKS) == 38 && all(h, STICK) == 0, "bois : " + all(h, LOG) + ", " + all(h, PLANKS) + ", " + all(h, STICK));
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Un joueur emporte les planches pendant la fabrication : l'Entrepôt cherche un autre chemin au lieu d'attendre. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 9000)
    public static void warehouse_finds_another_way_when_stock_is_taken(GameTestHelper h) {
        OutputBlockEntity out = workshop(h);
        ServerPlayer p = TestPlayers.join(h, "wh_detour");
        stock(h, 0, PLANKS, 4);
        stock(h, 1, LOG, 3);
        stock(h, 2, IRON, 3);
        List<WarehouseService.Asked> said = new java.util.ArrayList<>();
        h.startSequence().thenIdle(5).thenExecute(() -> ask(h, p, PICKAXE, 1, said))
                .thenWaitUntil(() -> h.assertTrue(!said.isEmpty(), "calcul en cours"))
                .thenExecute(() -> {
                    need(h, orders(h).size() == 2, "les planches suffisent : " + running(h));
                    RackBlockEntity r = be(h, STOCK);
                    need(h, r.handExtract(0, 4) == 4, "planches à prendre");
                })
                .thenWaitUntil(() -> h.assertTrue(orders(h).isEmpty(), running(h)))
                .thenExecute(() -> {
                    need(h, Bins.count(out.bin(), PICKAXE) == 1 && all(h, LOG) == 2 && all(h, IRON) == 0, "fini : " + all(h, LOG) + " bûches, " + all(h, IRON) + " fer");
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Annuler l'objet voulu arrête aussi ses étapes, et rien ne se perd. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 9000)
    public static void warehouse_cancelling_a_wish_stops_its_steps(GameTestHelper h) {
        workshop(h);
        ServerPlayer p = TestPlayers.join(h, "wh_stop");
        stock(h, 0, LOG, 40);
        stock(h, 1, RAW, 60);
        stock(h, 2, COAL, 16);
        List<WarehouseService.Asked> said = new java.util.ArrayList<>();
        h.startSequence().thenIdle(5).thenExecute(() -> ask(h, p, PICKAXE, 20, said))
                .thenWaitUntil(() -> h.assertTrue(!said.isEmpty() && all(h, IRON) > 2, "au travail : " + (said.isEmpty() ? "" : running(h))))
                .thenExecute(() -> {
                    Order inner = orders(h).stream().filter(o -> o.group != null).findFirst().orElseThrow();
                    need(h, !svc(h).cancelOrder(net(h), inner.id), "une étape ne s'annule pas seule");
                    need(h, svc(h).cancelOrder(net(h), orders(h).stream().filter(o -> o.group == null).findFirst().orElseThrow().id), "annulation refusée");
                })
                .thenWaitUntil(() -> h.assertTrue(orders(h).isEmpty() && net(h).works.stream().allMatch(w -> w.free()) && carried(h, RAW) + carried(h, IRON) == 0, running(h)))
                .thenExecute(() -> {
                    need(h, all(h, RAW) + all(h, IRON) + 3 * all(h, PICKAXE) == 60, "fer : " + all(h, RAW) + ", " + all(h, IRON) + ", " + all(h, PICKAXE));
                    need(h, all(h, PICKAXE) < 20, "tout a été fait malgré l'arrêt");
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Stock minimum : une seule fabrication, le compte juste, et rien au Terminal. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 9000)
    public static void warehouse_keeps_a_minimum(GameTestHelper h) {
        OutputBlockEntity out = workshop(h);
        ServerPlayer p = TestPlayers.join(h, "wh_minimum");
        stock(h, 0, LOG, 20);
        stock(h, 1, STICK, 5);
        int[] most = {0};
        h.onEachTick(() -> most[0] = net(h) == null ? 0 : (int) Math.max(most[0], orders(h).stream().filter(o -> o.group == null).count()));
        h.startSequence().thenIdle(5).thenExecute(() -> need(h, svc(h).rule(p, be(h, MIDDLE), STICK, 32, false), "règle refusée"))
                .thenWaitUntil(() -> h.assertTrue(inRacks(h, STICK) >= 32 && orders(h).isEmpty(), "bâtons : " + inRacks(h, STICK) + ", " + running(h)))
                .thenIdle(300)
                .thenExecute(() -> {
                    need(h, inRacks(h, STICK) == 33 && orders(h).isEmpty() && most[0] == 1, "à la fin : " + inRacks(h, STICK) + " bâtons, " + most[0] + " à la fois");
                    need(h, Bins.count(out.bin(), STICK) == 0, "bâtons au Terminal");
                    need(h, svc(h).rule(p, be(h, MIDDLE), STICK, 0, false) && svc(h).rules(net(h)).isEmpty(), "règle encore là");
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Un objet interdit n'est jamais pris, même seul en stock ; permis de nouveau, il sert. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 2000)
    public static void warehouse_never_uses_a_banned_item(GameTestHelper h) {
        workshop(h);
        ServerPlayer p = TestPlayers.join(h, "wh_interdit");
        stock(h, 0, BIRCH, 10);
        List<CompletableFuture<Planner.Plan<ItemKey>>> asked = new java.util.ArrayList<>();
        h.startSequence().thenIdle(5)
                .thenExecute(() -> {
                    need(h, svc(h).rule(p, be(h, MIDDLE), BIRCH, 0, true), "règle refusée");
                    asked.add(svc(h).plan(net(h), STICK, 4));
                })
                .thenWaitUntil(() -> h.assertTrue(asked.get(0).isDone(), "calcul en cours"))
                .thenExecute(() -> {
                    Planner.Plan<ItemKey> plan = asked.get(0).join();
                    need(h, plan.outcome() == Planner.Outcome.MISSING && plan.taken().isEmpty(), "plan : " + plan);
                    svc(h).rule(p, be(h, MIDDLE), BIRCH, 0, false);
                    asked.add(svc(h).plan(net(h), STICK, 4));
                })
                .thenWaitUntil(() -> h.assertTrue(asked.get(1).isDone(), "calcul en cours"))
                .thenExecute(() -> {
                    Planner.Plan<ItemKey> plan = asked.get(1).join();
                    need(h, plan.outcome() == Planner.Outcome.OK && plan.taken().equals(Map.of(BIRCH, 2L)), "plan : " + plan);
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Sans four, le verre n'a pas de chemin ; commandes, règles et cartes intelligentes se relisent telles quelles. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 2000)
    public static void warehouse_wishes_are_saved_and_impossible_ones_refused(GameTestHelper h) {
        workshop(h);
        ServerPlayer p = TestPlayers.join(h, "wh_verre");
        stock(h, 0, SAND, 30);
        stock(h, 1, COAL, 30);
        List<WarehouseService.Asked> said = new java.util.ArrayList<>();
        Card<ItemKey> smart = new Card<>(Card.SMART, List.of(), List.of(new Card.Part<>(GLASS, 1)));
        need(h, smart.equals(RecipeCardItem.read(RecipeCardItem.written(smart))), "carte intelligente relue");
        h.startSequence().thenIdle(5).thenExecute(() -> ask(h, p, GLASS, 5, said))
                .thenWaitUntil(() -> h.assertTrue(!said.isEmpty(), "calcul en cours"))
                .thenExecute(() -> {
                    need(h, said.get(0).count() == 0 && orders(h).isEmpty(), "un haut fourneau ne fait pas de verre");
                    ask(h, p, PICKAXE, 1, said);
                })
                .thenWaitUntil(() -> h.assertTrue(said.size() == 2, "calcul en cours"))
                .thenIdle(20)
                .thenExecute(() -> {
                    need(h, said.get(1).count() == 1, "ce qui manque est attendu : " + said.get(1).message().getString());
                    for (Order o : orders(h)) {
                        Order back = Order.load(o.save());
                        need(h, back != null && back.smart == o.smart && back.quiet == o.quiet && java.util.Objects.equals(back.group, o.group) && back.card.equals(o.card), "commande relue");
                        need(h, o.cause == Cause.MISSING, "attend : " + running(h));
                    }
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Critère de S8.5 : l'achat de ce qui manque. Jamais au-dessus du prix accepté, payé une fois, livré par Messager, puis fabriqué. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 9000, batch = "warehouse_buys_what_is_missing")
    public static void warehouse_buys_what_is_missing(GameTestHelper h) {
        OutputBlockEntity out = workshop(h);
        BlockPos in = new BlockPos(9, 1, 3);
        h.setBlock(in.south(), MessengerContent.ORDER_TERMINAL.get());
        h.setBlock(in, facing(WarehouseContent.IMPORTER.get(), Direction.NORTH).setValue(PortBlock.TO, Direction.SOUTH));
        ServerPlayer p = TestPlayers.join(h, "wh_achat");
        AbstractTerminalBlockEntity terminal = (AbstractTerminalBlockEntity) h.getBlockEntity(in.south());
        terminal.setOwner(p);
        PortBlockEntity port = be(h, in);
        port.setOwner(p);
        MinecraftServer server = h.getLevel().getServer();
        ShopService shop = ShopService.get(server);
        shop.resetStateForTests();
        shop.reloadFrom(new ShopCatalog(List.of(), List.of(sold("iron", Items.IRON_INGOT), sold("raw_iron", Items.RAW_IRON))));
        shop.comptoirs().forEach(shop::unregisterComptoir);
        GlobalPos comptoir = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(new BlockPos(5, 1, 4)));
        shop.registerComptoir(comptoir);
        EconomyService eco = EconomyService.get(server);
        long start = eco.balance(p.getUUID()) + 100_000;
        eco.credit(p.getUUID(), 100_000, TxType.ADMIN, "test");
        stock(h, 0, STICK, 2);
        stock(h, 1, COAL, 8);
        WishFeed wish = new WishFeed();
        wish.want(PICKAXE, 1);
        JsonObject[] seen = {new JsonObject()};
        List<Boolean> said = new java.util.ArrayList<>();
        h.startSequence().thenIdle(20)
                .thenWaitUntil(() -> {
                    seen[0] = wish.json(p, svc(h), net(h));
                    h.assertTrue(seen[0].has("offer") && seen[0].getAsJsonObject("offer").get("total").getAsLong() > 0, "devis : " + seen[0]);
                })
                .thenExecute(() -> {
                    long total = seen[0].getAsJsonObject("offer").get("total").getAsLong();
                    wish.buy(p, be(h, MIDDLE), net(h), total - 1, (text, ok) -> said.add(ok));
                    need(h, said.equals(List.of(false)) && eco.balance(p.getUUID()) == start && orders(h).isEmpty(), "acheté plus cher que le prix accepté");
                    wish.buy(p, be(h, MIDDLE), net(h), total, (text, ok) -> said.add(ok));
                    need(h, eco.balance(p.getUUID()) == start - total, "débit : " + (start - eco.balance(p.getUUID())) + " pour " + total);
                    need(h, wish.json(p, svc(h), net(h)).size() == 0, "le devis reste ouvert : un second clic rachèterait");
                    wish.buy(p, be(h, MIDDLE), net(h), total, (text, ok) -> said.add(ok));
                    need(h, eco.balance(p.getUUID()) == start - total, "payé deux fois");
                })
                .thenWaitUntil(() -> h.assertTrue(said.size() == 3 && orders(h).isEmpty() && Bins.count(out.bin(), PICKAXE) == 1, said + " " + running(h)))
                .thenExecute(() -> {
                    shop.unregisterComptoir(comptoir);
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    private static Article sold(String id, Item item) {
        return new Article(id, ForgeRegistries.ITEMS.getKey(item), Optional.empty(), ItemMatch.ID, OptionalLong.of(250), OptionalLong.empty(), OptionalLong.empty(), OptionalInt.empty(), Optional.empty(),
                "test", 0, CatalogText.of(id, id), CatalogText.EMPTY, false, false);
    }
}
