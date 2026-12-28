package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.crew.CrewRank;
import fr.eriniumgroup.skyzer.crew.CrewRight;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.crew.Crest;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.warehouse.Guest;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.warehouse.craft.OutputBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.garage.Beacon;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlock;
import fr.eriniumgroup.skyzer.warehouse.hub.HubBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.hub.HubMenu;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlock;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.trip.Basket;
import fr.eriniumgroup.skyzer.warehouse.trip.Trip;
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
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;

import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.MIDDLE;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.WEST;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.be;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.facing;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.inRacks;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.lane;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.need;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.svc;

/** Confort (M29, S11 et S17) : droits, panier, réglages des ports, gyrophare, absence. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WarehouseComfortGameTests {

    private static final ItemKey IRON = key(Items.IRON_INGOT), GOLD = key(Items.GOLD_INGOT), DIRT = key(Items.DIRT);
    private static final BlockPos STOCK = new BlockPos(1, 1, 1), IN = new BlockPos(7, 1, 3), OUT = new BlockPos(8, 1, 3);

    private WarehouseComfortGameTests() {}

    private static ItemKey key(Item i) {
        return ItemKey.of(new ItemStack(i));
    }

    private static <T extends WarehouseBlockEntity> T place(GameTestHelper h, Block b, BlockPos at) {
        for (int x = 6; x <= at.getX(); x++) {
            if (h.getBlockState(new BlockPos(x, 1, 3)).isAir()) {
                h.setBlock(new BlockPos(x, 1, 3), WarehouseContent.CABLE.get());
            }
        }
        var s = facing(b, Direction.NORTH);
        h.setBlock(at, s.hasProperty(PortBlock.TO) ? s.setValue(PortBlock.TO, Direction.SOUTH) : s);
        return be(h, at);
    }

    private static ChestBlockEntity chest(GameTestHelper h, BlockPos port) {
        h.setBlock(port.south(), Blocks.CHEST);
        return (ChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(port.south()));
    }

    private static long in(ChestBlockEntity c, Item item) {
        long n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) {
            n += c.getItem(i).is(item) ? c.getItem(i).getCount() : 0;
        }
        return n;
    }

    private static void rights(GameTestHelper h, ServerPlayer p, WarehouseBlockEntity at, WarehouseRight... expected) {
        EnumSet<WarehouseRight> got = EnumSet.noneOf(WarehouseRight.class), want = EnumSet.noneOf(WarehouseRight.class);
        want.addAll(java.util.List.of(expected));
        for (WarehouseRight r : WarehouseRight.values()) {
            if (WarehouseAccess.may(p, at, r)) {
                got.add(r);
            }
        }
        need(h, got.equals(want), p.getGameProfile().getName() + " : " + got + " au lieu de " + want);
    }

    /** Sans Équipage : la liste blanche. Avec : les rangs, et la liste blanche dort. */
    @GameTest(template = "empty11x3x5")
    public static void warehouse_rights_follow_the_list_then_the_ranks(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        ServerPlayer owner = TestPlayers.join(h, "wd_moi"), friend = TestPlayers.join(h, "wd_ami"), mate = TestPlayers.join(h, "wd_recrue");
        CrewService crews = CrewService.get(owner.server);
        EconomyService.get(owner.server).credit(owner.getUUID(), 1_000_000, TxType.ADMIN, "droits");
        try {
            hub.setOwner(owner);
            rights(h, owner, hub, WarehouseRight.values());
            rights(h, friend, hub);
            need(h, svc(h).welcome(owner.getUUID(), new Guest(friend.getUUID(), "wd_ami", Guest.START)), "ajout refusé");
            rights(h, friend, hub, WarehouseRight.SEE, WarehouseRight.DEPOSIT, WarehouseRight.TAKE);
            svc(h).welcome(owner.getUUID(), svc(h).guest(owner.getUUID(), friend.getUUID()).with(WarehouseRight.TAKE, false).with(WarehouseRight.CRAFT, true));
            rights(h, friend, hub, WarehouseRight.SEE, WarehouseRight.DEPOSIT, WarehouseRight.CRAFT);
            // sans le droit de prendre, ni le retrait ni le dépôt ne se vident à la main
            hub.move(IRON, 5);
            hub.input().setStackInSlot(0, new ItemStack(Items.DIRT, 3));
            HubMenu menu = new HubMenu(1, friend.getInventory(), h.absolutePos(MIDDLE), hub);
            need(h, !menu.slots.get(0).mayPickup(friend) && !menu.slots.get(HubBlockEntity.SLOTS).mayPickup(friend), "il peut prendre");
            need(h, menu.slots.get(HubBlockEntity.SLOTS + 1).mayPlace(new ItemStack(Items.DIRT)), "il ne peut pas déposer");
            menu.quickMoveStack(friend, 0);
            need(h, friend.getInventory().countItem(Items.IRON_INGOT) == 0 && Bins.count(hub.output(), IRON) == 5, "maj + clic a pris quand même");

            var founded = crews.found(owner, "Liste Droits", "WDRT", new Crest("star", "moon", 0x3EE6C4, 0xFEDCBA));
            need(h, founded.ok(), "Équipage : " + founded);
            rights(h, friend, hub);
            var crew = crews.of(owner.getUUID()).orElseThrow();
            need(h, crews.invite(owner, mate.getUUID(), "wd_recrue").ok() && crews.join(mate, crew.id()).ok(), "recrue refusée");
            rights(h, mate, hub, WarehouseRight.SEE, WarehouseRight.DEPOSIT);
            need(h, crews.setRight(owner, CrewRank.RECRUIT, CrewRight.WAREHOUSE_TAKE, true).ok(), "droit refusé");
            rights(h, mate, hub, WarehouseRight.SEE, WarehouseRight.DEPOSIT, WarehouseRight.TAKE);
            crews.dissolve(owner, "Liste Droits");
            rights(h, friend, hub, WarehouseRight.SEE, WarehouseRight.DEPOSIT, WarehouseRight.CRAFT);
            svc(h).expel(owner.getUUID(), friend.getUUID());
            rights(h, friend, hub);
        } finally {
            if (crews.of(owner.getUUID()).isPresent()) {
                crews.dissolve(owner, "Liste Droits");
            }
            svc(h).expel(owner.getUUID(), friend.getUUID());
            TestPlayers.leave(owner);
            TestPlayers.leave(friend);
            TestPlayers.leave(mate);
        }
        h.succeed();
    }

    /** Un panier part en une seule tournée, ce qui manque n'arrête pas le reste, et il se redemande une fois gardé. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 3000)
    public static void warehouse_basket_comes_in_one_trip(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        RackBlockEntity rack = be(h, STOCK), other = be(h, STOCK.east(2));
        need(h, rack.handInsert(0, IRON, 200) == 200 && other.handInsert(0, GOLD, 40) == 40, "remplissage");
        ServerPlayer p = TestPlayers.join(h, "wd_panier");
        Map<ItemKey, Long> want = new LinkedHashMap<>();
        want.put(IRON, 100L);
        want.put(GOLD, 64L); // il n'y en a que 40
        want.put(DIRT, 5L); // il n'y en a pas
        h.startSequence().thenIdle(5)
                .thenExecute(() -> {
                    need(h, svc(h).ask(p, hub, want).count() == 140, "quantité promise");
                    Trip t = svc(h).trips().stream().filter(x -> p.getUUID().equals(x.player)).findFirst().orElseThrow();
                    need(h, svc(h).trips().stream().filter(x -> p.getUUID().equals(x.player)).count() == 1 && t.asked().equals(Map.of(IRON, 100L, GOLD, 40L)), "tournée : " + t.asked());
                    need(h, Trip.load(t.save()).asked().equals(t.asked()), "panier perdu à la sauvegarde");
                    need(h, svc(h).keep(p.getUUID(), new Basket("Chantier", want)) && svc(h).keep(p.getUUID(), new Basket("chantier", Map.of(IRON, 20L))), "panier non gardé");
                    need(h, svc(h).baskets(p.getUUID()).size() == 1, "le même nom remplace");
                    for (int i = 1; i < Basket.MAX; i++) {
                        need(h, svc(h).keep(p.getUUID(), new Basket("n" + i, Map.of(IRON, 1L))), "refusé avant huit");
                    }
                    need(h, !svc(h).keep(p.getUUID(), new Basket("de trop", Map.of(IRON, 1L))), "neuvième accepté");
                    need(h, Basket.load(new Basket("x", want).save()).items().equals(want), "panier relu");
                })
                .thenWaitUntil(() -> h.assertTrue(Bins.count(hub.output(), IRON) == 100 && Bins.count(hub.output(), GOLD) == 40, "au Hub : " + Bins.content(hub.output())))
                .thenExecute(() -> {
                    need(h, inRacks(h, IRON) == 100 && inRacks(h, GOLD) == 0, "racks : " + inRacks(h, IRON) + ", " + inRacks(h, GOLD));
                    need(h, svc(h).ask(p, hub, svc(h).baskets(p.getUUID()).get(0).items()).count() == 20, "panier redemandé");
                    svc(h).baskets(p.getUUID()).forEach(b -> svc(h).drop(p.getUUID(), b.name()));
                    need(h, svc(h).baskets(p.getUUID()).isEmpty(), "panier non oublié");
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** « Au plus » : l'Exporteur s'arrête à la quantité, et recommence quand on se sert. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_exporter_stops_at_the_limit(GameTestHelper h) {
        lane(h);
        need(h, WarehouseGameTests.<RackBlockEntity>be(h, STOCK).handInsert(0, IRON, 400) == 400, "remplissage");
        PortBlockEntity port = place(h, WarehouseContent.EXPORTER.get(), OUT);
        ChestBlockEntity chest = chest(h, OUT);
        port.choose(new ItemStack(Items.IRON_INGOT));
        port.setUpTo(20);
        h.onEachTick(() -> need(h, in(chest, Items.IRON_INGOT) <= 20, "trop : " + in(chest, Items.IRON_INGOT)));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(in(chest, Items.IRON_INGOT) == 20, "au coffre : " + in(chest, Items.IRON_INGOT)))
                .thenIdle(200)
                .thenExecute(() -> {
                    need(h, Bins.count(port.buffer(), IRON) == 0, "le port garde " + Bins.count(port.buffer(), IRON));
                    chest.clearContent();
                })
                .thenWaitUntil(() -> h.assertTrue(in(chest, Items.IRON_INGOT) == 20, "de nouveau : " + in(chest, Items.IRON_INGOT)))
                .thenSucceed();
    }

    /** « Au plus » : l'Importeur compte les racks et les Porteurs, et laisse le reste où il est. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 3000)
    public static void warehouse_importer_stops_at_the_limit(GameTestHelper h) {
        lane(h);
        need(h, WarehouseGameTests.<RackBlockEntity>be(h, STOCK).handInsert(0, IRON, 50) == 50, "remplissage");
        PortBlockEntity port = place(h, WarehouseContent.IMPORTER.get(), IN);
        port.setUpTo(150);
        ChestBlockEntity chest = chest(h, IN);
        for (int i = 0; i < 5; i++) {
            chest.setItem(i, new ItemStack(Items.IRON_INGOT, 64));
        }
        h.onEachTick(() -> need(h, in(chest, Items.IRON_INGOT) >= 220, "trop pris, reste " + in(chest, Items.IRON_INGOT)));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(inRacks(h, IRON) == 150, "racks : " + inRacks(h, IRON)))
                .thenIdle(200)
                .thenExecute(() -> need(h, inRacks(h, IRON) == 150 && in(chest, Items.IRON_INGOT) == 220, "après : " + inRacks(h, IRON)))
                .thenSucceed();
    }

    /** « Tout sauf » vide les racks de tout le reste ; « peu importe l'usure » prend les outils abîmés. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_exporter_takes_all_but_and_any_wear(GameTestHelper h) {
        lane(h);
        RackBlockEntity rack = be(h, STOCK);
        ItemStack worn = new ItemStack(Items.IRON_PICKAXE);
        worn.setDamageValue(37);
        need(h, rack.handInsert(0, IRON, 60) == 60 && rack.handInsert(1, GOLD, 30) == 30 && rack.handInsert(2, ItemKey.of(worn), 1) == 1, "remplissage");
        PortBlockEntity port = place(h, WarehouseContent.EXPORTER.get(), OUT);
        ChestBlockEntity chest = chest(h, OUT);
        port.choose(new ItemStack(Items.IRON_PICKAXE));
        port.setAnyWear(true);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(in(chest, Items.IRON_PICKAXE) == 1, "la pioche usée n'est pas venue"))
                .thenIdle(100)
                .thenExecute(() -> {
                    need(h, in(chest, Items.IRON_INGOT) == 0 && in(chest, Items.GOLD_INGOT) == 0, "autre chose est venu");
                    port.filter().setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
                    port.setExcept(true);
                })
                .thenWaitUntil(() -> h.assertTrue(in(chest, Items.GOLD_INGOT) == 30, "or : " + in(chest, Items.GOLD_INGOT)))
                .thenIdle(100)
                .thenExecute(() -> need(h, in(chest, Items.IRON_INGOT) == 0 && inRacks(h, IRON) == 60, "le fer devait rester"))
                .thenSucceed();
    }

    /** Le gyrophare passe au rouge quand le Porteur est bloqué, sans faire relire le réseau. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 1200)
    public static void warehouse_beacon_turns_red(GameTestHelper h) {
        lane(h);
        boolean[] seen = {false, false};
        h.startSequence().thenIdle(60)
                .thenExecute(() -> {
                    need(h, h.getBlockState(WEST).getValue(GarageBlock.BEACON) == Beacon.OFF, "allumé pour rien");
                    svc(h).porter(be(h, WEST).storeId()).problem = fr.eriniumgroup.skyzer.warehouse.porter.Porter.Problem.FULL;
                })
                // les autres essais posent aussi des Entrepôts : on compare avant et après, dans le même tick
                .thenWaitUntil(() -> {
                    h.assertTrue(seen[0] || !svc(h).stale(h.getLevel()), "plan déjà à relire");
                    if (seen[0]) {
                        return;
                    }
                    seen[0] = true;
                    Beacon other = h.getBlockState(WEST).getValue(GarageBlock.BEACON) == Beacon.STUCK ? Beacon.OFF : Beacon.STUCK; // un vrai changement
                    var s = h.getBlockState(WEST).setValue(GarageBlock.BEACON, other);
                    WarehouseBlockEntity before = be(h, WEST);
                    h.getLevel().setBlock(h.absolutePos(WEST), s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    seen[1] = be(h, WEST) == before && !svc(h).stale(h.getLevel());
                })
                .thenExecute(() -> need(h, seen[1], "le Garage a été remplacé, ou le plan sera relu pour rien"))
                .thenSucceed();
    }

    /** L'objet va au Terminal le plus proche de celui qui commande ; sans lui, il est noté pour son retour. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_order_goes_to_the_nearest_output(GameTestHelper h) {
        lane(h);
        need(h, WarehouseGameTests.<RackBlockEntity>be(h, STOCK).handInsert(0, IRON, 90) == 90, "remplissage");
        place(h, WarehouseContent.CRAFT_STATION.get(), new BlockPos(7, 1, 3));
        OutputBlockEntity near = place(h, WarehouseContent.OUTPUT.get(), new BlockPos(6, 1, 3)), far = place(h, WarehouseContent.OUTPUT.get(), new BlockPos(9, 1, 3));
        ServerPlayer p = TestPlayers.join(h, "wd_proche");
        Vec3 at = Vec3.atCenterOf(h.absolutePos(new BlockPos(10, 1, 4)));
        p.teleportTo(at.x, at.y, at.z);
        ItemKey block = key(Items.IRON_BLOCK);
        var card = fr.eriniumgroup.skyzer.warehouse.craft.Cards.table(h.getLevel(), java.util.Collections.nCopies(9, IRON));
        h.startSequence().thenIdle(5)
                .thenExecute(() -> need(h, svc(h).order(p, be(h, MIDDLE), card, 5).count() == 5, "commande refusée"))
                .thenWaitUntil(() -> h.assertTrue(Bins.count(far.bin(), block) == 5, "au Terminal choisi : " + Bins.count(far.bin(), block)))
                .thenExecute(() -> need(h, Bins.count(near.bin(), block) == 0, "à l'autre Terminal"))
                .thenExecute(() -> TestPlayers.leave(p))
                .thenSucceed();
    }

    /** Une commande finie sans lui l'attend, puis se raconte une seule fois à son retour. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_tells_what_happened_while_away(GameTestHelper h) {
        lane(h);
        need(h, WarehouseGameTests.<RackBlockEntity>be(h, STOCK).handInsert(0, IRON, 90) == 90, "remplissage");
        place(h, WarehouseContent.CRAFT_STATION.get(), new BlockPos(7, 1, 3));
        place(h, WarehouseContent.OUTPUT.get(), new BlockPos(9, 1, 3));
        ItemKey block = key(Items.IRON_BLOCK);
        java.util.UUID who = TestPlayers.offlineUuid("wd_absent");
        ServerPlayer[] p = {null};
        h.startSequence().thenIdle(5)
                .thenExecute(() -> svc(h).make(who, "wd_absent", be(h, MIDDLE), block, 4))
                .thenWaitUntil(() -> h.assertTrue(svc(h).away(who).equals(Map.of(block, 4L)), "gardé : " + svc(h).away(who)))
                .thenExecute(() -> p[0] = TestPlayers.join(h, "wd_absent"))
                .thenWaitUntil(() -> h.assertTrue(svc(h).away(who).isEmpty(), "pas encore raconté"))
                .thenExecute(() -> TestPlayers.leave(p[0]))
                .thenSucceed();
    }

    /** Ce qui manque pour fabriquer se nomme : un four, tant qu'aucun n'est relié. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 1200)
    public static void warehouse_names_the_missing_machine(GameTestHelper h) {
        lane(h);
        ItemKey glass = key(Items.GLASS);
        h.startSequence().thenIdle(5)
                .thenExecute(() -> svc(h).plan(svc(h).net(be(h, MIDDLE)), glass, 1))
                .thenWaitUntil(() -> h.assertTrue(svc(h).machineFor(svc(h).net(be(h, MIDDLE)), glass) != null, "aucune machine nommée"))
                .thenExecute(() -> {
                    WarehouseNet net = svc(h).net(be(h, MIDDLE));
                    need(h, svc(h).machineFor(net, key(Items.BEDROCK)) == null, "une machine ferait de la bedrock");
                    need(h, "".equals(svc(h).machineFor(net, key(Items.CRAFTING_TABLE))), "l'établi se fait à la Station");
                }).thenSucceed();
    }
}
