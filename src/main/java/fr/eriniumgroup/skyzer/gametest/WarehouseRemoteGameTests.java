package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseLinks;
import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.remote.ChipItem;
import fr.eriniumgroup.skyzer.warehouse.remote.Link;
import fr.eriniumgroup.skyzer.warehouse.remote.RegistrarBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.remote.RegistrarHandlers;
import fr.eriniumgroup.skyzer.warehouse.remote.RemoteBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.remote.RemoteMenu;
import fr.eriniumgroup.skyzer.warehouse.remote.TabletItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.EAST;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.MIDDLE;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.WEST;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.be;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.facing;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.inRacks;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.lane;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.need;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.svc;

/** L'Entrepôt à distance (M27, S9) : puces, envois payés, sommeil et réveil. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WarehouseRemoteGameTests {

    private static final ItemKey IRON = ItemKey.of(new ItemStack(Items.IRON_INGOT));
    private static final BlockPos DESK = new BlockPos(6, 1, 3), FAR = new BlockPos(9, 1, 4), STOCK = new BlockPos(1, 1, 1);
    private static final long STACK = 50_000;

    private WarehouseRemoteGameTests() {}

    /** Une allée, 640 lingots, un Terminal d'enregistrement à côté du Hub. */
    private static void office(GameTestHelper h) {
        lane(h);
        h.setBlock(DESK, facing(WarehouseContent.REGISTRAR.get(), Direction.NORTH));
        RackBlockEntity rack = be(h, STOCK); // une case de base tient huit piles
        need(h, rack.handInsert(0, IRON, 512) == 512 && rack.handInsert(1, IRON, 128) == 128, "remplissage");
    }

    private static WarehouseLinks links(GameTestHelper h) {
        return svc(h).links();
    }

    private static ItemStack chip(GameTestHelper h) {
        ItemStack s = new ItemStack(WarehouseContent.CHIP.get());
        ChipItem.write(s, links(h).create(be(h, DESK)));
        return s;
    }

    private static RemoteBlockEntity remote(GameTestHelper h, ItemStack chip, long energy) {
        h.setBlock(FAR, facing(WarehouseContent.REMOTE.get(), Direction.NORTH));
        RemoteBlockEntity r = be(h, FAR);
        r.chip().setStackInSlot(0, chip);
        r.setEnergy(energy);
        return r;
    }

    private static long carried(GameTestHelper h) {
        return svc(h).porter(be(h, WEST).storeId()).cargo.getOrDefault(IRON, 0L) + svc(h).porter(be(h, EAST).storeId()).cargo.getOrDefault(IRON, 0L);
    }

    private static long all(GameTestHelper h, RemoteBlockEntity r) {
        return inRacks(h, IRON) + carried(h) + WarehouseGameTests.<RegistrarBlockEntity>be(h, DESK).content().getOrDefault(IRON, 0L) + Bins.count(r.in(), IRON) + Bins.count(r.out(), IRON);
    }

    /** Comme si les chunks de l'Entrepôt n'étaient plus chargés, puis comme s'ils revenaient. */
    private static void sleep(GameTestHelper h, boolean on) {
        for (BlockPos p : BlockPos.betweenClosed(0, 1, 0, 10, 2, 3)) {
            if (h.getLevel().getBlockEntity(h.absolutePos(p)) instanceof WarehouseBlockEntity b) {
                if (on) {
                    b.onChunkUnloaded();
                } else {
                    b.onLoad();
                }
            }
        }
    }

    /** Une puce vierge se lie d'un clic, se nomme, se révoque ; celle d'un inconnu n'ouvre rien. */
    @GameTest(template = "empty11x3x5")
    public static void warehouse_chip_links_renames_and_is_cut_off(GameTestHelper h) {
        office(h);
        ServerPlayer p = TestPlayers.join(h, "wh_puce"), other = TestPlayers.join(h, "wh_puce2");
        RegistrarBlockEntity desk = be(h, DESK);
        desk.setOwner(p);
        ItemStack blank = new ItemStack(WarehouseContent.CHIP.get(), 3);
        RegistrarHandlers.link(p, desk, blank);
        need(h, blank.getCount() == 2, "une seule puce est prise");
        ItemStack mine = p.getInventory().items.stream().filter(s -> ChipItem.id(s) != null).findFirst().orElse(ItemStack.EMPTY);
        Link l = links(h).of(mine);
        need(h, l != null && l.store().equals(desk.storeId()), "la puce mène à ce Terminal");
        links(h).set(l.named("Base", 3));
        need(h, "Base".equals(links(h).of(mine).name()), "le nom suit la puce");
        need(h, links(h).may(p, l, fr.eriniumgroup.skyzer.warehouse.WarehouseRight.SEE) && !links(h).may(other, l, fr.eriniumgroup.skyzer.warehouse.WarehouseRight.SEE), "seul le propriétaire y a droit");
        ItemStack forged = new ItemStack(WarehouseContent.CHIP.get());
        ChipItem.write(forged, new Link(java.util.UUID.randomUUID(), l.store(), l.at(), other.getUUID(), "", 0));
        need(h, links(h).of(forged) == null, "une puce forgée ne mène nulle part");
        links(h).revoke(l.id());
        need(h, links(h).of(mine) == null, "une puce coupée ne mène plus nulle part");
        h.succeed();
    }

    /** Demande de loin : un robot apporte, l'envoi est payé au centime près, rien ne manque. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 3000)
    public static void warehouse_sends_far_away_for_its_exact_price(GameTestHelper h) {
        office(h);
        ServerPlayer p = TestPlayers.join(h, "wh_loin");
        RemoteBlockEntity r = remote(h, chip(h), 1_000_000);
        h.startSequence().thenIdle(5).thenExecute(() -> need(h, links(h).fetch(p, r, links(h).of(r.chip().getStackInSlot(0)), IRON, 96).count() == 96, "demande refusée"))
                .thenWaitUntil(() -> h.assertTrue(Bins.count(r.out(), IRON) == 96, "arrivés : " + Bins.count(r.out(), IRON) + " " + r.hold()))
                .thenExecute(() -> {
                    need(h, r.energy() == 1_000_000 - STACK * 3 / 2, "énergie : " + r.energy());
                    need(h, all(h, r) == 640, "total : " + all(h, r));
                }).thenSucceed();
    }

    /** Critère 95 : sans énergie rien ne part ni ne disparaît ; ça repart dès qu'il y en a. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_without_energy_nothing_leaves(GameTestHelper h) {
        office(h);
        ServerPlayer p = TestPlayers.join(h, "wh_vide");
        RemoteBlockEntity r = remote(h, chip(h), STACK - 1);
        RegistrarBlockEntity desk = be(h, DESK);
        h.startSequence().thenIdle(5).thenExecute(() -> links(h).fetch(p, r, links(h).of(r.chip().getStackInSlot(0)), IRON, 64))
                .thenWaitUntil(() -> h.assertTrue(desk.content().getOrDefault(IRON, 0L) == 64, "au quai : " + desk.content()))
                .thenIdle(60)
                .thenExecute(() -> {
                    need(h, Bins.count(r.out(), IRON) == 0 && r.energy() == STACK - 1, "rien ne devait partir");
                    need(h, r.hold() == RemoteBlockEntity.Hold.ENERGY, "raison : " + r.hold());
                    need(h, all(h, r) == 640, "total : " + all(h, r));
                    r.setEnergy(STACK);
                })
                .thenWaitUntil(() -> h.assertTrue(Bins.count(r.out(), IRON) == 64 && r.energy() == 0, "envoi attendu, énergie " + r.energy()))
                .thenSucceed();
    }

    /** Dépôt de loin : la pile arrive au quai, un robot la range. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 3000)
    public static void warehouse_stores_what_comes_from_afar(GameTestHelper h) {
        office(h);
        RemoteBlockEntity r = remote(h, chip(h), 1_000_000);
        r.in().setStackInSlot(0, IRON.stack(64));
        r.in().setStackInSlot(5, IRON.stack(10));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(inRacks(h, IRON) == 714, "rangés : " + inRacks(h, IRON) + " " + r.hold()))
                .thenExecute(() -> need(h, r.energy() == 1_000_000 - STACK - (STACK * 10 + 63) / 64, "énergie : " + r.energy())).thenSucceed();
    }

    /** Le Terminal distant est cassé pendant qu'un robot apporte : l'objet retourne dans les racks. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_remote_broken_on_the_way(GameTestHelper h) {
        office(h);
        ServerPlayer p = TestPlayers.join(h, "wh_casse");
        RemoteBlockEntity r = remote(h, chip(h), 0);
        RegistrarBlockEntity desk = be(h, DESK);
        h.startSequence().thenIdle(5).thenExecute(() -> links(h).fetch(p, r, links(h).of(r.chip().getStackInSlot(0)), IRON, 128))
                .thenWaitUntil(() -> h.assertTrue(desk.content().getOrDefault(IRON, 0L) > 0, "rien au quai"))
                .thenExecute(() -> h.setBlock(FAR, Blocks.AIR))
                .thenWaitUntil(() -> h.assertTrue(inRacks(h, IRON) == 640, "rangés : " + inRacks(h, IRON) + ", quai " + desk.content()))
                .thenSucceed();
    }

    /** Critère 88 : l'Entrepôt dort. On voit son dernier stock, la demande attend, et part à son réveil. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_asleep_remembers_then_wakes(GameTestHelper h) {
        office(h);
        ServerPlayer p = TestPlayers.join(h, "wh_dort");
        ItemStack chip = chip(h);
        RemoteBlockEntity r = remote(h, chip, 1_000_000);
        Link l = links(h).of(chip);
        List<Integer> seen = new ArrayList<>();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(links(h).memory(l) != null && links(h).memory(l).stock().getOrDefault(IRON, 0L) == 640, "stock pas encore retenu"))
                .thenExecute(() -> {
                    sleep(h, true);
                    need(h, links(h).awake(l) == null, "il devrait dormir");
                    WarehouseService.Asked a = links(h).fetch(p, r, l, IRON, 64);
                    need(h, a.count() == 64 && links(h).pending(l.store()).size() == 1, "demande gardée");
                    seen.add(links(h).pending(l.store()).size());
                })
                .thenIdle(150)
                .thenExecute(() -> {
                    need(h, links(h).memory(l).stock().getOrDefault(IRON, 0L) == 640, "le dernier état connu a été écrasé");
                    need(h, Bins.count(r.out(), IRON) == 0 && links(h).pending(l.store()).size() == 1, "rien ne part tant qu'il dort");
                    sleep(h, false);
                })
                .thenWaitUntil(() -> h.assertTrue(Bins.count(r.out(), IRON) == 64, "arrivés : " + Bins.count(r.out(), IRON)))
                .thenExecute(() -> need(h, links(h).pending(l.store()).isEmpty() && all(h, r) == 640, "total : " + all(h, r)))
                .thenSucceed();
    }

    /** Critère 89 : le Terminal distant est dans le Nether ; le même envoi coûte quatre fois plus. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_sends_to_another_dimension(GameTestHelper h) {
        office(h);
        ServerPlayer p = TestPlayers.join(h, "wh_nether");
        ServerLevel nether = h.getLevel().getServer().getLevel(Level.NETHER);
        need(h, nether != null, "pas de Nether");
        BlockPos at = h.absolutePos(FAR).atY(70);
        ChunkPos c = new ChunkPos(at);
        nether.setChunkForced(c.x, c.z, true);
        nether.getChunkAt(at);
        nether.setBlockAndUpdate(at, facing(WarehouseContent.REMOTE.get(), Direction.NORTH));
        RemoteBlockEntity r = (RemoteBlockEntity) nether.getBlockEntity(at);
        r.chip().setStackInSlot(0, chip(h));
        r.setEnergy(1_000_000);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(svc(h).store(r.storeId()) == r, "bloc pas encore chargé"))
                .thenExecute(() -> links(h).fetch(p, r, links(h).of(r.chip().getStackInSlot(0)), IRON, 64))
                .thenWaitUntil(() -> h.assertTrue(Bins.count(r.out(), IRON) == 64, "arrivés : " + Bins.count(r.out(), IRON) + " " + r.hold()))
                .thenExecute(() -> {
                    need(h, r.energy() == 1_000_000 - 4 * STACK, "énergie : " + r.energy());
                    need(h, all(h, r) == 640, "total : " + all(h, r));
                    nether.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
                    nether.setChunkForced(c.x, c.z, false);
                }).thenSucceed();
    }

    /** Le quai relu date d'avant un envoi : la pile encore posée là s'efface, elle ne part pas une seconde fois. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 2000)
    public static void warehouse_desk_older_than_a_shipment_does_not_send_twice(GameTestHelper h) {
        office(h);
        ServerPlayer p = TestPlayers.join(h, "wh_vieux");
        CompoundTag[] before = new CompoundTag[1];
        RemoteBlockEntity r = remote(h, chip(h), 0);
        RegistrarBlockEntity desk = be(h, DESK);
        h.startSequence().thenIdle(5).thenExecute(() -> links(h).fetch(p, r, links(h).of(r.chip().getStackInSlot(0)), IRON, 64))
                .thenWaitUntil(() -> h.assertTrue(desk.content().getOrDefault(IRON, 0L) == 64 && carried(h) == 0, "au quai : " + desk.content()))
                .thenExecute(() -> {
                    before[0] = desk.saveWithFullMetadata();
                    r.setEnergy(1_000_000);
                })
                .thenWaitUntil(() -> h.assertTrue(Bins.count(r.out(), IRON) == 64, "pas parti"))
                .thenExecute(() -> {
                    desk.load(before[0]);
                    svc(h).loaded(desk);
                    need(h, desk.content().isEmpty() && desk.owed(IRON) == 0, "au quai " + desk.content() + ", dette " + desk.owed(IRON));
                })
                .thenIdle(100)
                .thenExecute(() -> need(h, Bins.count(r.out(), IRON) == 64 && all(h, r) == 640, "total : " + all(h, r)))
                .thenSucceed();
    }

    /** Le joueur a emporté 64 lingots que la coupure a rendus aux racks : autant d'objets font le voyage et s'effacent, sans énergie. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 3000)
    public static void warehouse_remote_repays_after_a_crash(GameTestHelper h) {
        office(h);
        RemoteBlockEntity r = remote(h, chip(h), 0);
        r.owe(IRON, 64);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(r.owed(IRON) == 0, "dette : " + r.owed(IRON)))
                .thenIdle(220)
                .thenExecute(() -> need(h, all(h, r) == 576 && Bins.count(r.out(), IRON) == 0, "total : " + all(h, r)))
                .thenSucceed();
    }

    /** Une reprise rend des objets sans place : ils rentrent au bac d'arrivée et ne créent pas d'énergie. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 400)
    public static void warehouse_remote_stows_without_making_energy(GameTestHelper h) {
        office(h);
        RemoteBlockEntity r = remote(h, ItemStack.EMPTY, 1000);
        r.keep(IRON, 64);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(r.kept().isEmpty(), "encore gardé : " + r.kept()))
                .thenExecute(() -> need(h, r.energy() == 1000 && Bins.count(r.out(), IRON) == 64, "énergie " + r.energy() + ", arrivés " + Bins.count(r.out(), IRON)))
                .thenSucceed();
    }

    /** Deux fabrications demandées pendant son sommeil : la seconde attend la fin de la recherche, elle n'est pas oubliée. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 2000)
    public static void warehouse_two_wishes_wait_for_its_waking(GameTestHelper h) {
        office(h);
        h.setBlock(new BlockPos(7, 1, 3), facing(WarehouseContent.CRAFT_STATION.get(), Direction.NORTH));
        ServerPlayer p = TestPlayers.join(h, "wh_deux");
        Link l = links(h).of(chip(h));
        ItemKey block = ItemKey.of(new ItemStack(Items.IRON_BLOCK)), bars = ItemKey.of(new ItemStack(Items.IRON_BARS));
        h.startSequence().thenIdle(5).thenExecute(() -> {
                    sleep(h, true);
                    links(h).later(p, l, block, 1, null);
                    links(h).later(p, l, bars, 16, null);
                    need(h, links(h).pending(l.store()).size() == 2, "deux demandes gardées");
                    sleep(h, false);
                })
                .thenWaitUntil(() -> h.assertTrue(links(h).pending(l.store()).isEmpty(), "attendent encore : " + links(h).pending(l.store()).size()))
                .thenWaitUntil(() -> {
                    var orders = svc(h).orders(svc(h).net(WarehouseGameTests.<RegistrarBlockEntity>be(h, DESK)));
                    for (ItemKey k : List.of(block, bars)) {
                        h.assertTrue(orders.stream().anyMatch(o -> o.card.result().key().equals(k)) || inRacks(h, k) > 0, "oubliée : " + k.token());
                    }
                }).thenSucceed();
    }

    /** Une puce volée ne remplit pas les racks d'un autre, même glissée après coup ; celle du propriétaire, si. */
    @GameTest(template = "empty11x3x5")
    public static void warehouse_stolen_chip_fills_nothing(GameTestHelper h) {
        office(h);
        ServerPlayer mine = TestPlayers.join(h, "wh_moi"), thief = TestPlayers.join(h, "wh_voleur");
        WarehouseGameTests.<RegistrarBlockEntity>be(h, DESK).setOwner(mine);
        ItemStack chip = chip(h);
        RemoteBlockEntity r = remote(h, ItemStack.EMPTY, 0);
        BlockPos at = h.absolutePos(FAR);
        RemoteMenu his = new RemoteMenu(1, thief.getInventory(), at, r), my = new RemoteMenu(2, mine.getInventory(), at, r);
        int in = 1 + RemoteBlockEntity.SLOTS;
        need(h, !his.getSlot(0).mayPlace(chip) && my.getSlot(0).mayPlace(chip), "pose de la puce");
        need(h, his.getSlot(0).mayPlace(new ItemStack(WarehouseContent.CHIP.get())), "une puce vierge se pose toujours");
        r.chip().setStackInSlot(0, chip);
        need(h, !his.getSlot(in).mayPlace(IRON.stack(1)) && my.getSlot(in).mayPlace(IRON.stack(1)), "dépôt");
        h.succeed();
    }

    /** Une puce coupée pendant que son Terminal distant dort : le quai se libère sans l'attendre. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 3000)
    public static void warehouse_desk_is_freed_when_a_sleeping_chip_is_cut(GameTestHelper h) {
        office(h);
        ServerPlayer p = TestPlayers.join(h, "wh_coupe");
        RemoteBlockEntity r = remote(h, chip(h), 0);
        RegistrarBlockEntity desk = be(h, DESK);
        h.startSequence().thenIdle(15).thenExecute(() -> links(h).fetch(p, r, links(h).of(r.chip().getStackInSlot(0)), IRON, 64))
                .thenWaitUntil(() -> h.assertTrue(desk.content().getOrDefault(IRON, 0L) == 64, "au quai : " + desk.content()))
                .thenExecute(r::onChunkUnloaded)
                .thenIdle(60)
                .thenExecute(() -> {
                    need(h, desk.content().getOrDefault(IRON, 0L) == 64, "tant que la puce vaut, le quai attend");
                    links(h).revoke(ChipItem.id(r.chip().getStackInSlot(0)));
                })
                .thenWaitUntil(() -> h.assertTrue(inRacks(h, IRON) == 640, "rangés : " + inRacks(h, IRON)))
                .thenSucceed();
    }

    /** Ce qu'on retient d'un Entrepôt endormi, et ce qu'on lui a demandé, survit à un redémarrage. */
    @GameTest(template = "empty3x3x3")
    public static void warehouse_memory_and_requests_survive_a_save(GameTestHelper h) {
        ItemStack named = new ItemStack(Items.DIAMOND_SWORD);
        named.setHoverName(net.minecraft.network.chat.Component.literal("Épée d'été"));
        java.util.Map<ItemKey, Long> stock = java.util.Map.of(IRON, 12_345_678_901L, ItemKey.of(named), 1L);
        var kept = fr.eriniumgroup.skyzer.warehouse.remote.Memory.of(stock, 1_798_000_000_000L);
        need(h, kept.equals(fr.eriniumgroup.skyzer.warehouse.remote.Memory.load(kept.save())), "mémoire relue : " + fr.eriniumgroup.skyzer.warehouse.remote.Memory.load(kept.save()));
        for (java.util.UUID to : new java.util.UUID[] {null, java.util.UUID.randomUUID()}) {
            var asked = new fr.eriniumgroup.skyzer.warehouse.remote.Pending(java.util.UUID.randomUUID(), java.util.UUID.randomUUID(), java.util.UUID.randomUUID(), "wh_note", ItemKey.of(named), 3, to, 5L);
            need(h, asked.equals(fr.eriniumgroup.skyzer.warehouse.remote.Pending.load(asked.save())), "demande relue");
        }
        h.succeed();
    }

    /** Critère 89 : une Tablette, trois puces, trois Entrepôts dont un dans le Nether ; chaque puce mène au sien. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 1000)
    public static void warehouse_tablet_reaches_three_warehouses(GameTestHelper h) {
        office(h);
        ServerPlayer p = TestPlayers.join(h, "wh_trois");
        h.setBlock(FAR, facing(WarehouseContent.REGISTRAR.get(), Direction.NORTH));
        ServerLevel nether = h.getLevel().getServer().getLevel(Level.NETHER);
        need(h, nether != null, "pas de Nether");
        BlockPos at = h.absolutePos(FAR).atY(74);
        ChunkPos c = new ChunkPos(at);
        nether.setChunkForced(c.x, c.z, true);
        nether.getChunkAt(at);
        nether.setBlockAndUpdate(at, facing(WarehouseContent.REGISTRAR.get(), Direction.NORTH));
        List<RegistrarBlockEntity> desks = List.of(be(h, DESK), be(h, FAR), (RegistrarBlockEntity) nether.getBlockEntity(at));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(desks.stream().allMatch(d -> svc(h).store(d.storeId()) == d && svc(h).net(d) != null), "blocs pas encore chargés"))
                .thenExecute(() -> {
                    need(h, desks.stream().map(d -> svc(h).net(d)).distinct().count() == 3, "trois Entrepôts séparés attendus");
                    ItemStack tablet = new ItemStack(WarehouseContent.TABLET.get());
                    List<ItemStack> chips = new ArrayList<>();
                    for (RegistrarBlockEntity d : desks) {
                        d.setOwner(p);
                        ItemStack s = new ItemStack(WarehouseContent.CHIP.get());
                        ChipItem.write(s, links(h).create(d));
                        chips.add(s);
                    }
                    for (int i = 0; i < 3; i++) {
                        TabletItem.setChip(tablet, chips.get(i));
                        Link l = links(h).of(TabletItem.chip(tablet));
                        need(h, l != null && links(h).may(p, l, WarehouseRight.SEE) && links(h).awake(l) == desks.get(i), "puce " + i + " : " + l);
                        need(h, svc(h).net(links(h).awake(l)).stock().getOrDefault(IRON, 0L) == (i == 0 ? 640 : 0), "stock " + i);
                    }
                    links(h).revoke(ChipItem.id(chips.get(2)));
                    need(h, links(h).of(TabletItem.chip(tablet)) == null, "la puce coupée ouvre encore");
                    nether.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
                    nether.setChunkForced(c.x, c.z, false);
                    TestPlayers.leave(p);
                }).thenSucceed();
    }
}
