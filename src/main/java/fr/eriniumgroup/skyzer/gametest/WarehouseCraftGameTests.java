package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.craft.AutomationBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.AutomationMenu;
import fr.eriniumgroup.skyzer.warehouse.craft.C2SFillCard;
import fr.eriniumgroup.skyzer.warehouse.craft.Card;
import fr.eriniumgroup.skyzer.warehouse.craft.Cards;
import fr.eriniumgroup.skyzer.warehouse.craft.Cause;
import fr.eriniumgroup.skyzer.warehouse.craft.CouplerBlock;
import fr.eriniumgroup.skyzer.warehouse.craft.CouplerBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.CraftHandlers;
import fr.eriniumgroup.skyzer.warehouse.craft.Order;
import fr.eriniumgroup.skyzer.warehouse.craft.OutputBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.RecipeCardItem;
import fr.eriniumgroup.skyzer.warehouse.craft.StationMenu;
import fr.eriniumgroup.skyzer.warehouse.craft.WorkBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.trip.Trip;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Collections;
import java.util.List;

import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.EAST;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.MIDDLE;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.WEST;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.be;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.facing;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.inRacks;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.lane;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.need;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.svc;

/** Fabrication (M25, S8) : Station, Coupleur, cartes et commandes. Aucun objet ne se perd ni ne se crée. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WarehouseCraftGameTests {

    private static final ItemKey IRON = key(Items.IRON_INGOT), BLOCK = key(Items.IRON_BLOCK), RAW = key(Items.RAW_IRON), COAL = key(Items.COAL), DIRT = key(Items.DIRT),
            DIAMOND = key(Items.DIAMOND);
    static final BlockPos A = new BlockPos(7, 1, 3), OUT = new BlockPos(8, 1, 3), B = new BlockPos(9, 1, 3), STOCK = new BlockPos(1, 1, 1);

    private WarehouseCraftGameTests() {}

    static ItemKey key(Item i) {
        return ItemKey.of(new ItemStack(i));
    }

    /** Un poste devant la voie, relié au Hub du milieu de proche en proche. */
    static <T extends fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity> T place(GameTestHelper h, Block b, BlockPos at) {
        for (int x = 6; x < at.getX(); x++) {
            if (h.getBlockState(new BlockPos(x, 1, 3)).isAir()) {
                h.setBlock(new BlockPos(x, 1, 3), WarehouseContent.CABLE.get());
            }
        }
        h.setBlock(at, facing(b, Direction.NORTH));
        return be(h, at);
    }

    static CouplerBlockEntity coupler(GameTestHelper h, Block machine) {
        h.setBlock(A.south(), machine);
        place(h, WarehouseContent.COUPLER.get(), A);
        h.setBlock(A, facing(WarehouseContent.COUPLER.get(), Direction.NORTH).setValue(CouplerBlock.TO, Direction.SOUTH));
        return be(h, A);
    }

    private static Card<ItemKey> compact(GameTestHelper h) {
        Card<ItemKey> c = Cards.table(h.getLevel(), Collections.nCopies(9, IRON));
        need(h, c != null && c.result().key().equals(BLOCK), "la grille ne donne pas un bloc de fer");
        return c;
    }

    static Card<ItemKey> card(String machine, ItemKey in, ItemKey out) {
        return new Card<>(machine, List.of(new Card.Part<>(in, 1)), List.of(new Card.Part<>(out, 1)));
    }

    static void stock(GameTestHelper h, int slot, ItemKey k, int n) {
        long left = n; // un rack normal garde 512 lingots par case
        for (int i = 0; i < 9 && left > 0; i++) {
            left -= WarehouseGameTests.<RackBlockEntity>be(h, STOCK.east(i)).handInsert(slot, k, left);
        }
        need(h, left == 0, "remplissage de " + k + ", reste " + left);
    }

    private static long carried(GameTestHelper h, ItemKey k) {
        return svc(h).porter(be(h, WEST).storeId()).cargo.getOrDefault(k, 0L) + svc(h).porter(be(h, EAST).storeId()).cargo.getOrDefault(k, 0L);
    }

    /** Tout ce qui existe de cet objet dans l'Entrepôt : racks, robots, postes, Terminal. */
    static long all(GameTestHelper h, ItemKey k) {
        WarehouseNet net = svc(h).net(be(h, MIDDLE));
        return net == null ? -1 : inRacks(h, k) + carried(h, k) + net.works.stream().mapToLong(w -> w.inside(k)).sum() + net.outputs.stream().mapToLong(o -> Bins.count(o.bin(), k)).sum();
    }

    static List<Order> orders(GameTestHelper h) {
        return svc(h).orders(svc(h).net(be(h, MIDDLE)));
    }

    /** Deux Stations se partagent une commande ; le résultat est au Terminal et le compte est juste à chaque tick. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_two_stations_share_an_order(GameTestHelper h) {
        lane(h);
        WorkBlockEntity a = place(h, WarehouseContent.CRAFT_STATION.get(), A);
        OutputBlockEntity out = place(h, WarehouseContent.OUTPUT.get(), OUT);
        WorkBlockEntity b = place(h, WarehouseContent.CRAFT_STATION.get(), B);
        ServerPlayer p = TestPlayers.join(h, "wh_fabrique");
        stock(h, 0, IRON, 1000);
        boolean[] both = {false};
        h.onEachTick(() -> {
            long n = all(h, IRON) + 9 * all(h, BLOCK);
            need(h, n < 0 || n == 1000, "compte : " + n);
            both[0] |= a.ticket() != null && b.ticket() != null;
        });
        h.startSequence().thenIdle(5)
                .thenExecute(() -> need(h, svc(h).order(p, be(h, MIDDLE), compact(h), 100).count() == 100, "commande refusée"))
                .thenWaitUntil(() -> h.assertTrue(orders(h).isEmpty(), "en cours : " + orders(h).stream().map(o -> o.made + "/" + o.wanted() + " " + o.cause).toList()))
                .thenExecute(() -> {
                    need(h, Bins.count(out.bin(), BLOCK) == 100, "au Terminal : " + Bins.count(out.bin(), BLOCK));
                    need(h, inRacks(h, IRON) == 100, "reste : " + inRacks(h, IRON));
                    need(h, both[0], "une seule Station a travaillé");
                    need(h, a.free() && b.free(), "un poste garde quelque chose");
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Il manque du fer : la Station fait ce qu'elle peut, dit ce qui manque, et finit quand il arrive. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_order_waits_for_what_is_missing(GameTestHelper h) {
        lane(h);
        place(h, WarehouseContent.CRAFT_STATION.get(), A);
        OutputBlockEntity out = place(h, WarehouseContent.OUTPUT.get(), OUT);
        ServerPlayer p = TestPlayers.join(h, "wh_manque");
        stock(h, 0, IRON, 20);
        h.startSequence().thenIdle(5)
                .thenExecute(() -> need(h, svc(h).order(p, be(h, MIDDLE), compact(h), 5).count() == 5, "commande refusée"))
                .thenWaitUntil(() -> h.assertTrue(Bins.count(out.bin(), BLOCK) == 2 && orders(h).get(0).cause == Cause.MISSING, "premier lot en cours"))
                .thenExecute(() -> {
                    need(h, inRacks(h, IRON) == 2 && orders(h).get(0).made == 2, "reste : " + inRacks(h, IRON));
                    stock(h, 0, IRON, 30);
                })
                .thenWaitUntil(() -> h.assertTrue(orders(h).isEmpty(), "second lot en cours"))
                .thenExecute(() -> {
                    need(h, Bins.count(out.bin(), BLOCK) == 5 && all(h, IRON) == 5, "à la fin : " + all(h, IRON));
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Annuler rend tout ce qui n'est pas transformé, même déjà posé sur la Station. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_cancelled_order_gives_everything_back(GameTestHelper h) {
        lane(h);
        WorkBlockEntity a = place(h, WarehouseContent.CRAFT_STATION.get(), A);
        ServerPlayer p = TestPlayers.join(h, "wh_annule");
        stock(h, 0, IRON, 900);
        h.startSequence().thenIdle(5)
                .thenExecute(() -> need(h, svc(h).order(p, be(h, MIDDLE), compact(h), 100).count() == 100, "commande refusée"))
                .thenWaitUntil(() -> h.assertTrue(all(h, BLOCK) > 0, "rien de fait encore"))
                .thenExecute(() -> need(h, svc(h).cancelOrder(svc(h).net(a), orders(h).get(0).id), "annulation refusée"))
                .thenWaitUntil(() -> h.assertTrue(orders(h).isEmpty() && a.free() && inRacks(h, IRON) + 9 * inRacks(h, BLOCK) == 900,
                        "retour : " + inRacks(h, IRON) + " fer, " + inRacks(h, BLOCK) + " blocs"))
                .thenExecute(() -> {
                    need(h, inRacks(h, IRON) > 0, "tout a été fabriqué malgré l'annulation");
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Un haut fourneau reconnu tout seul : minerai et charbon apportés, lingots au Terminal, rien à régler. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 6000)
    public static void warehouse_coupler_runs_a_blast_furnace(GameTestHelper h) {
        lane(h);
        CouplerBlockEntity c = coupler(h, Blocks.BLAST_FURNACE);
        OutputBlockEntity out = place(h, WarehouseContent.OUTPUT.get(), OUT);
        ServerPlayer p = TestPlayers.join(h, "wh_fourneau");
        stock(h, 0, RAW, 40);
        stock(h, 1, COAL, 64);
        h.startSequence().thenIdle(5)
                .thenExecute(() -> {
                    need(h, c.machineId().equals("minecraft:blast_furnace"), "machine : " + c.machineId());
                    need(h, svc(h).order(p, be(h, MIDDLE), card("minecraft:blast_furnace", RAW, IRON), 12).count() == 12, "commande refusée");
                })
                .thenWaitUntil(() -> h.assertTrue(svc(h).coming(c.storeId()).containsKey(RAW), "départ attendu"))
                .thenExecute(() -> need(h, svc(h).coming(c.storeId()).containsKey(COAL), "le charbon ne part pas avec le minerai"))
                .thenWaitUntil(() -> h.assertTrue(orders(h).isEmpty(), "en cours : " + orders(h).stream().map(o -> o.made + "/" + o.wanted() + " " + o.cause + " " + c.cause()).toList()))
                .thenExecute(() -> {
                    need(h, Bins.count(out.bin(), IRON) == 12, "au Terminal : " + Bins.count(out.bin(), IRON));
                    need(h, all(h, RAW) == 28, "minerai : " + all(h, RAW));
                    need(h, all(h, COAL) >= 48, "charbon : " + all(h, COAL));
                    need(h, c.pace() > 90 && c.pace() < 130, "durée apprise : " + c.pace());
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Deux fourneaux, une petite commande : une seule tournée apporte aux deux minerai et charbon. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_small_lots_share_one_round(GameTestHelper h) {
        lane(h);
        CouplerBlockEntity a = coupler(h, Blocks.BLAST_FURNACE);
        OutputBlockEntity out = place(h, WarehouseContent.OUTPUT.get(), OUT);
        h.setBlock(B.south(), Blocks.BLAST_FURNACE);
        h.setBlock(B, facing(WarehouseContent.COUPLER.get(), Direction.NORTH).setValue(CouplerBlock.TO, Direction.SOUTH));
        CouplerBlockEntity b = be(h, B);
        ServerPlayer p = TestPlayers.join(h, "wh_tournee");
        stock(h, 0, RAW, 40);
        stock(h, 1, COAL, 64);
        java.util.Map<java.util.UUID, String> harvests = new java.util.LinkedHashMap<>();
        h.onEachTick(() -> svc(h).trips().stream().filter(t -> t.kind == Trip.Kind.HARVEST && t.stops.stream().anyMatch(x -> x.store().equals(a.storeId()) || x.store().equals(b.storeId())))
                .forEach(t -> harvests.computeIfAbsent(t.id, id -> h.getTick() + " " + t.stops.stream().map(x -> (x.take() ? "-" : "+") + x.count() + " " + x.key().item()).toList())));
        h.startSequence().thenIdle(5)
                .thenExecute(() -> need(h, svc(h).order(p, be(h, MIDDLE), card("minecraft:blast_furnace", RAW, IRON), 12).count() == 12, "commande refusée"))
                .thenWaitUntil(() -> h.assertTrue(svc(h).coming(a.storeId()).containsKey(RAW) && svc(h).coming(b.storeId()).containsKey(RAW), "départ attendu"))
                .thenExecute(() -> {
                    var rounds = svc(h).trips().stream().filter(t -> t.stops.stream().anyMatch(x -> x.store().equals(a.storeId()) || x.store().equals(b.storeId()))).toList();
                    need(h, rounds.size() == 1 && rounds.get(0).stops.stream().filter(x -> !x.take() && x.key().equals(RAW)).mapToLong(x -> x.count()).sum() == 12, "tournées : " + rounds.size());
                })
                .thenWaitUntil(() -> h.assertTrue(orders(h).isEmpty(), "en cours : " + orders(h).stream().map(o -> o.made + "/" + o.wanted() + " " + o.cause).toList()))
                .thenExecute(() -> {
                    need(h, Bins.count(out.bin(), IRON) == 12 && all(h, RAW) == 28, "au Terminal : " + Bins.count(out.bin(), IRON) + ", minerai : " + all(h, RAW));
                    need(h, harvests.size() <= 4, "un voyage par lingot : " + harvests.values());
                    need(h, a.pace() > 0 && b.pace() > 0, "un fourneau n'a pas servi");
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Une machine qui pousse son résultat : le second Coupleur le reçoit, la commande du premier l'obtient. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_coupler_receives_what_a_machine_pushes(GameTestHelper h) {
        lane(h);
        CouplerBlockEntity c = coupler(h, Blocks.HOPPER);
        h.setBlock(A.south(), Blocks.HOPPER.defaultBlockState().setValue(net.minecraft.world.level.block.HopperBlock.FACING, Direction.EAST));
        OutputBlockEntity out = place(h, WarehouseContent.OUTPUT.get(), OUT);
        h.setBlock(OUT.south(), facing(WarehouseContent.COUPLER.get(), Direction.NORTH).setValue(CouplerBlock.TO, Direction.WEST));
        ServerPlayer p = TestPlayers.join(h, "wh_pousse");
        stock(h, 0, DIRT, 30);
        h.startSequence().thenIdle(5)
                .thenExecute(() -> need(h, svc(h).order(p, be(h, MIDDLE), card("minecraft:hopper", DIRT, DIRT), 12).count() == 12, "commande refusée"))
                .thenWaitUntil(() -> h.assertTrue(orders(h).isEmpty(), "en cours : " + orders(h).stream().map(o -> o.made + "/" + o.wanted() + " " + o.cause + " " + c.cause()).toList()))
                .thenExecute(() -> {
                    need(h, Bins.count(out.bin(), DIRT) == 12, "au Terminal : " + Bins.count(out.bin(), DIRT));
                    need(h, all(h, DIRT) == 30, "terre : " + all(h, DIRT));
                    need(h, ground(h, DIRT) == 0, "au sol : " + ground(h, DIRT));
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Une carte fausse ne crée rien : ce qui sort vraiment est rangé, la carte est marquée et le joueur sait pourquoi. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 9000)
    public static void warehouse_wrong_card_makes_nothing(GameTestHelper h) {
        lane(h);
        CouplerBlockEntity c = coupler(h, Blocks.BLAST_FURNACE);
        AutomationBlockEntity cards = place(h, WarehouseContent.AUTOMATION.get(), OUT);
        ServerPlayer p = TestPlayers.join(h, "wh_faux");
        stock(h, 0, RAW, 2);
        stock(h, 1, COAL, 64);
        stock(h, 2, DIRT, 10);
        Card<ItemKey> wrong = card("minecraft:blast_furnace", RAW, DIAMOND), refused = card("minecraft:blast_furnace", DIRT, DIAMOND);
        cards.insert(new ItemStack(WarehouseContent.RECIPE_CARD.get(), 2));
        need(h, cards.write(wrong), "carte refusée");
        h.onEachTick(() -> need(h, all(h, DIAMOND) <= 0, "un diamant est apparu"));
        // un reste dans la machine : elle refuse ; une fois vidée, elle avale la terre sans rien en faire, et on la reprend
        net.minecraft.world.Container oven = (net.minecraft.world.Container) h.getBlockEntity(A.south());
        oven.setItem(0, new ItemStack(net.minecraft.world.item.Items.SAND));
        h.startSequence().thenIdle(5)
                .thenExecute(() -> need(h, svc(h).order(p, be(h, MIDDLE), refused, 1).count() == 1, "commande refusée"))
                .thenWaitUntil(() -> h.assertTrue(orders(h).get(0).cause == Cause.REFUSED, "refus attendu, cause : " + orders(h).get(0).cause))
                .thenExecute(() -> oven.setItem(0, ItemStack.EMPTY))
                .thenWaitUntil(() -> h.assertTrue(orders(h).get(0).cause == Cause.NO_OUTPUT, "silence attendu, cause : " + orders(h).get(0).cause))
                .thenExecute(() -> svc(h).cancelOrder(svc(h).net(c), orders(h).get(0).id))
                .thenWaitUntil(() -> h.assertTrue(orders(h).isEmpty() && inRacks(h, DIRT) == 10, "la terre revient : " + inRacks(h, DIRT)))
                .thenExecute(() -> need(h, svc(h).order(p, be(h, MIDDLE), wrong, 2).count() == 2, "commande refusée"))
                .thenWaitUntil(() -> h.assertTrue(orders(h).get(0).cause == Cause.NO_OUTPUT, "cause : " + orders(h).get(0).cause))
                .thenWaitUntil(() -> h.assertTrue(inRacks(h, IRON) == 2, "lingots rangés : " + inRacks(h, IRON)))
                .thenExecute(() -> {
                    need(h, cards.cards().get(0).flagged(), "la carte n'est pas marquée");
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Un gâteau rend ses seaux : ce que la recette laisse retourne dans les racks. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_cake_gives_the_buckets_back(GameTestHelper h) {
        lane(h);
        WorkBlockEntity a = place(h, WarehouseContent.CRAFT_STATION.get(), A);
        OutputBlockEntity out = place(h, WarehouseContent.OUTPUT.get(), OUT);
        ServerPlayer p = TestPlayers.join(h, "wh_gateau");
        ItemKey milk = key(Items.MILK_BUCKET), sugar = key(Items.SUGAR), egg = key(Items.EGG), wheat = key(Items.WHEAT);
        stock(h, 0, milk, 6);
        stock(h, 1, sugar, 4);
        stock(h, 2, egg, 2);
        stock(h, 3, wheat, 6);
        Card<ItemKey> cake = Cards.table(h.getLevel(), List.of(milk, milk, milk, sugar, egg, sugar, wheat, wheat, wheat));
        need(h, cake != null && cake.result().key().equals(key(Items.CAKE)), "recette du gâteau");
        h.startSequence().thenIdle(5)
                .thenExecute(() -> need(h, svc(h).order(p, be(h, MIDDLE), cake, 2).count() == 2, "commande refusée"))
                .thenWaitUntil(() -> h.assertTrue(orders(h).isEmpty() && a.free() && carried(h, key(Items.BUCKET)) == 0, "en cours"))
                .thenExecute(() -> {
                    need(h, Bins.count(out.bin(), key(Items.CAKE)) == 2, "gâteaux : " + Bins.count(out.bin(), key(Items.CAKE)));
                    need(h, inRacks(h, key(Items.BUCKET)) == 6 && all(h, milk) == 0, "seaux : " + inRacks(h, key(Items.BUCKET)));
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Une Station cassée en plein travail : tout tombe au sol ou revient, et la commande dit qu'il n'y a plus de poste. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_broken_station_loses_nothing(GameTestHelper h) {
        lane(h);
        WorkBlockEntity a = place(h, WarehouseContent.CRAFT_STATION.get(), A);
        ServerPlayer p = TestPlayers.join(h, "wh_casse");
        stock(h, 0, IRON, 900);
        h.startSequence().thenIdle(5)
                .thenExecute(() -> need(h, svc(h).order(p, be(h, MIDDLE), compact(h), 100).count() == 100, "commande refusée"))
                .thenWaitUntil(() -> h.assertTrue(a.inside(IRON) > 0 && a.inside(BLOCK) > 0, "pas encore au travail"))
                .thenExecute(() -> h.destroyBlock(A))
                .thenWaitUntil(() -> h.assertTrue(svc(h).net(be(h, MIDDLE)) != null && !orders(h).isEmpty() && orders(h).get(0).cause == Cause.NO_PLACE, "la commande n'a rien vu"))
                .thenWaitUntil(() -> h.assertTrue(all(h, IRON) + 9 * all(h, BLOCK) + ground(h, IRON) + 9 * ground(h, BLOCK) == 900,
                        "compte : " + all(h, IRON) + " + " + ground(h, IRON) + " au sol, blocs " + all(h, BLOCK) + " + " + ground(h, BLOCK) + ", au sol : " + lying(h, IRON) + lying(h, BLOCK)))
                .thenIdle(100)
                .thenExecute(() -> {
                    need(h, all(h, IRON) + 9 * all(h, BLOCK) + ground(h, IRON) + 9 * ground(h, BLOCK) == 900, "le compte a bougé");
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Les piles tombées dans la salle de cet essai : plus large, on compterait celles des salles voisines. */
    private static java.util.stream.Stream<ItemEntity> fallen(GameTestHelper h, ItemKey k) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO), h.absolutePos(new BlockPos(10, 3, 4))).inflate(2)).stream().filter(e -> k.matches(e.getItem()));
    }

    private static String lying(GameTestHelper h, ItemKey k) {
        return fallen(h, k).map(e -> e.getItem().getCount() + "@" + h.relativePos(e.blockPosition()).toShortString()).toList().toString();
    }

    static long ground(GameTestHelper h, ItemKey k) {
        return fallen(h, k).mapToLong(e -> e.getItem().getCount()).sum();
    }

    /** Les cartes : écrire use une carte vierge, effacer la rend, prendre donne l'objet qui garde la recette. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 100)
    public static void warehouse_cards_are_written_erased_and_taken(GameTestHelper h) {
        lane(h);
        AutomationBlockEntity be = place(h, WarehouseContent.AUTOMATION.get(), A);
        Card<ItemKey> c = card("minecraft:furnace", RAW, IRON);
        need(h, !be.write(c), "écrit sans carte");
        need(h, be.insert(new ItemStack(WarehouseContent.RECIPE_CARD.get(), 3)) == 3 && be.blank() == 3, "dépôt des cartes");
        need(h, be.write(c) && be.write(compact(h)) && be.blank() == 1 && be.cards().size() == 2, "écriture");
        ItemStack taken = be.take(be.cards().get(0).id());
        need(h, c.equals(RecipeCardItem.read(taken)) && be.cards().size() == 1, "carte prise");
        need(h, be.erase(be.cards().get(0).id()) && be.blank() == 2 && be.cards().isEmpty(), "carte effacée");
        need(h, be.insert(taken) == 1 && be.cards().size() == 1 && be.blank() == 2, "carte remise");
        h.succeed();
    }

    /** Les cases de recette sont des images : ni clic, ni touche, ni « + » de JEI n'y met ou n'en sort un objet. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 200)
    public static void warehouse_ghost_slots_hold_no_items(GameTestHelper h) {
        lane(h);
        CouplerBlockEntity c = coupler(h, Blocks.BLAST_FURNACE);
        AutomationBlockEntity be = place(h, WarehouseContent.AUTOMATION.get(), OUT);
        ServerPlayer p = TestPlayers.join(h, "wh_images");
        BlockPos at = h.absolutePos(OUT);
        p.moveTo(at.getX() + .5, at.getY() + 1, at.getZ() + .5);
        p.getInventory().clearContent();
        h.startSequence().thenIdle(5).thenExecute(() -> {
            StationMenu s = new StationMenu(90, p.getInventory(), at);
            s.setCarried(new ItemStack(Items.IRON_INGOT, 12));
            s.clicked(0, 0, ClickType.PICKUP, p);
            s.clicked(1, 1, ClickType.PICKUP, p);
            need(h, s.getCarried().getCount() == 12 && IRON.equals(s.ghost(0)) && IRON.equals(s.ghost(1)), "le clic a pris un objet");
            s.setCarried(ItemStack.EMPTY);
            for (ClickType t : List.of(ClickType.PICKUP_ALL, ClickType.THROW, ClickType.SWAP, ClickType.CLONE, ClickType.QUICK_MOVE, ClickType.QUICK_CRAFT)) {
                s.clicked(0, 0, t, p);
            }
            need(h, s.getCarried().isEmpty() && p.getInventory().isEmpty(), "un objet est sorti d'une image");
            AutomationMenu m = new AutomationMenu(91, p.getInventory(), at);
            p.containerMenu = m;
            need(h, m.stillValid(p), "menu refusé");
            CraftHandlers.fill(p, new C2SFillCard(91, List.of("minecraft:smoker", "minecraft:blast_furnace"), List.of(List.of(new ItemStack(Items.RAW_IRON))), List.of(new ItemStack(Items.IRON_INGOT))));
            need(h, card("minecraft:blast_furnace", RAW, IRON).equals(m.card(h.getLevel())), "carte de JEI : " + m.card(h.getLevel()));
            CraftHandlers.fill(p, new C2SFillCard(91, List.of("minecraft:smoker"), List.of(List.of(new ItemStack(Items.BEEF))), List.of(new ItemStack(Items.COOKED_BEEF))));
            need(h, card("minecraft:blast_furnace", RAW, IRON).equals(m.card(h.getLevel())), "machine absente acceptée");
            p.containerMenu = p.inventoryMenu;
            need(h, p.getInventory().isEmpty() && be.cards().isEmpty(), "le + a créé un objet");
            TestPlayers.leave(p);
        }).thenSucceed();
    }

    /** Critère 82 : des poches pleines, tous les gestes d'un clavier et des paquets forgés : rien ne sort, rien n'entre, rien ne se lance. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 200)
    public static void warehouse_forged_clicks_and_orders_do_nothing(GameTestHelper h) {
        lane(h);
        WorkBlockEntity be = place(h, WarehouseContent.CRAFT_STATION.get(), OUT);
        ServerPlayer p = TestPlayers.join(h, "wh_forge"), far = TestPlayers.join(h, "wh_forge2");
        BlockPos at = h.absolutePos(OUT);
        p.moveTo(at.getX() + .5, at.getY() + 1, at.getZ() + .5);
        p.getInventory().clearContent();
        for (int i = 0; i < 9; i++) {
            p.getInventory().setItem(i, new ItemStack(Items.IRON_INGOT, 10 + i));
        }
        p.getInventory().setItem(20, new ItemStack(Items.IRON_INGOT, 64));
        int had = p.getInventory().countItem(Items.IRON_INGOT);
        h.startSequence().thenIdle(5).thenExecute(() -> {
            CraftHandlers.openStation(p, (fr.eriniumgroup.skyzer.warehouse.craft.CraftStationBlockEntity) be);
            need(h, p.containerMenu instanceof StationMenu, "Station fermée");
            StationMenu s = (StationMenu) p.containerMenu;
            s.setGhost(0, new ItemStack(Items.IRON_INGOT));
            for (int slot = 0; slot < 9; slot++) {
                for (int key = 0; key <= 40; key++) {
                    s.clicked(slot, key, ClickType.SWAP, p);
                }
                for (ClickType t : List.of(ClickType.THROW, ClickType.CLONE, ClickType.PICKUP_ALL)) {
                    s.clicked(slot, 0, t, p);
                    s.clicked(slot, 1, t, p);
                }
            }
            for (int slot = 0; slot < s.slots.size(); slot++) {
                s.clicked(slot, 0, ClickType.QUICK_MOVE, p);
            }
            // une pile tenue, étalée sur les images puis ramassée au double clic
            s.clicked(9 + 27, 0, ClickType.PICKUP, p);
            s.clicked(-999, 0, ClickType.QUICK_CRAFT, p);
            for (int slot = 0; slot < 9; slot++) {
                s.clicked(slot, 1, ClickType.QUICK_CRAFT, p);
            }
            s.clicked(-999, 2, ClickType.QUICK_CRAFT, p);
            s.clicked(0, 0, ClickType.PICKUP_ALL, p);
            int now = p.getInventory().countItem(Items.IRON_INGOT) + s.getCarried().getCount();
            need(h, now == had, "fer : " + now + " au lieu de " + had);
            need(h, h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(at).inflate(4)).isEmpty(), "un objet est tombé");

            s.clearGhosts();
            send(p, "order", "{\"count\":5}"); // grille vide
            s.setGhost(0, new ItemStack(Items.IRON_BLOCK));
            for (String n : List.of("0", "-5", "-9223372036854775808", "1e999999999", "\"12\"", "null", "{}", "true")) {
                send(p, "order", "{\"count\":" + n + "}");
            }
            send(p, "pick", "{\"item\":\"skyzer_beyond:nexiste_pas\"}");
            send(p, "pick", "{\"item\":{}}");
            send(p, "stop", "{\"id\":\"pas un identifiant\"}");
            send(p, "write", "{}"); // action d'un autre écran
            need(h, s.brush().isEmpty() && svc(h).orders(svc(h).net(be)).isEmpty(), "un paquet forgé a lancé quelque chose");
            send(far, "order", "{\"count\":5}"); // rien d'ouvert chez ce joueur
            p.moveTo(at.getX() + 30, at.getY(), at.getZ());
            send(p, "order", "{\"count\":5}"); // trop loin
            need(h, svc(h).orders(svc(h).net(be)).isEmpty(), "commande acceptée de trop loin");
            p.closeContainer();
            TestPlayers.leave(p);
            TestPlayers.leave(far);
        }).thenSucceed();
    }

    private static void send(ServerPlayer p, String action, String json) {
        fr.eriniumgroup.skyzer.web.WebActionRouter.dispatch(p, new fr.eriniumgroup.skyzer.web.packet.C2SWebAction(StationMenu.SCREEN, action, json));
    }
}
