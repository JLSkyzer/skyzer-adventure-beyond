package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.hub.HubBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.hub.HubMenu;
import fr.eriniumgroup.skyzer.warehouse.net.BlockStatus;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlock;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.porter.Porter;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackItem;
import fr.eriniumgroup.skyzer.warehouse.rack.RackTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * Entrepôt (M22) en monde : un Garage, deux rails, une colonne de racks et un Hub sur 3 × 3 blocs. Critères 75, 76, 78, 79,
 * 80, 86, 88, 91 et 92 du cahier.
 */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WarehouseGameTests {

    private static final BlockPos GARAGE = new BlockPos(0, 1, 1), RAIL = new BlockPos(1, 1, 1), RAIL2 = new BlockPos(2, 1, 1),
            RACK = new BlockPos(1, 1, 0), HUB = new BlockPos(2, 1, 2), CABLE = new BlockPos(0, 1, 0), CABLE2 = new BlockPos(1, 1, 2);
    private static final ItemKey IRON = ItemKey.of(new ItemStack(Items.IRON_INGOT)), GOLD = ItemKey.of(new ItemStack(Items.GOLD_INGOT));

    private WarehouseGameTests() {}

    private static void need(GameTestHelper h, boolean cond, String msg) {
        if (!cond) {
            h.fail(msg);
        }
    }

    private static WarehouseService svc(GameTestHelper h) {
        return WarehouseService.get(h.getLevel().getServer());
    }

    private static BlockState facing(Block b, Direction d) {
        return b.defaultBlockState().setValue(WarehouseBlock.FACING, d);
    }

    /** Pose l'Entrepôt : le câble (0, 0) relie Garage et racks, le câble (1, 2) relie Garage et Hub par le rail. */
    private static void build(GameTestHelper h, int racks) {
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
        for (int i = 0; i < racks; i++) {
            h.setBlock(RACK.above(i), facing(WarehouseContent.rack(RackTier.BASE), Direction.SOUTH));
        }
        h.setBlock(HUB, facing(WarehouseContent.HUB.get(), Direction.NORTH));
        h.setBlock(CABLE, joined(h, CABLE));
        h.setBlock(CABLE2, joined(h, CABLE2));
        h.setBlock(new BlockPos(0, 1, 2), joined(h, new BlockPos(0, 1, 2)));
        h.setBlock(RAIL, WarehouseContent.RAIL.get());
        h.setBlock(RAIL2, WarehouseContent.RAIL.get());
        h.setBlock(GARAGE, facing(WarehouseContent.GARAGE.get(), Direction.EAST));
        GarageBlockEntity g = be(h, GARAGE);
        g.setEnergy(g.capacity());
    }

    private static BlockState joined(GameTestHelper h, BlockPos pos) {
        return Block.updateFromNeighbourShapes(WarehouseContent.CABLE.get().defaultBlockState(), h.getLevel(), h.absolutePos(pos));
    }

    @SuppressWarnings("unchecked")
    private static <T extends WarehouseBlockEntity> T be(GameTestHelper h, BlockPos pos) {
        return (T) h.getBlockEntity(pos);
    }

    private static void drop(GameTestHelper h, ItemKey key, int n) {
        HubBlockEntity hub = be(h, HUB);
        for (int left = n; left > 0; left -= key.maxStack()) {
            need(h, ItemHandlerHelper.insertItem(hub.input(), key.stack(left), false).isEmpty(), "dépôt plein");
        }
    }

    private static long out(HubBlockEntity hub, ItemKey key) {
        long n = 0;
        for (int i = 0; i < HubBlockEntity.SLOTS; i++) {
            n += key.matches(hub.output().getStackInSlot(i)) ? hub.output().getStackInSlot(i).getCount() : 0;
        }
        return n;
    }

    private static long cargo(GameTestHelper h, WarehouseBlockEntity garage, ItemKey key) {
        Porter p = svc(h).porter(garage.storeId());
        return p == null ? 0 : p.cargo.getOrDefault(key, 0L);
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 900)
    public static void warehouse_stores_then_fetches_a_thousand(GameTestHelper h) {
        build(h, 2);
        ServerPlayer p = TestPlayers.join(h, "wh_mille");
        HubBlockEntity hub = be(h, HUB);
        RackBlockEntity a = be(h, RACK), b = be(h, RACK.above());
        GarageBlockEntity g = be(h, GARAGE);
        boolean[] carried = {false, false};
        boolean[] asked = {false};
        drop(h, IRON, 1000);
        h.onEachTick(() -> {
            long inRacks = a.storage().count(IRON) + b.storage().count(IRON), load = cargo(h, g, IRON);
            need(h, inRacks + load + hub.takeable(IRON) + out(hub, IRON) == 1000, "le compte n'y est plus");
            carried[asked[0] ? 1 : 0] |= load > 0;
        });
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(a.storage().count(IRON) + b.storage().count(IRON) == 1000, "rangement en cours"))
                .thenExecute(() -> {
                    asked[0] = true;
                    long n = svc(h).ask(p, hub, IRON, 5000).count();
                    need(h, n == 1000, "demande acceptée pour " + n);
                })
                .thenWaitUntil(() -> h.assertTrue(out(hub, IRON) == 1000, "livraison en cours"))
                .thenExecute(() -> need(h, carried[0] && carried[1], "des objets sont passés sans robot"))
                .thenExecute(() -> TestPlayers.leave(p))
                .thenSucceed();
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 900)
    public static void warehouse_serves_sixteen_high_not_seventeen(GameTestHelper h) {
        build(h, 17);
        HubBlockEntity hub = be(h, HUB);
        RackBlockEntity top = be(h, RACK.above(15)), over = be(h, RACK.above(16));
        ServerPlayer p = TestPlayers.join(h, "wh_haut");
        top.handInsert(0, GOLD, 10);
        h.startSequence().thenIdle(5)
                .thenExecute(() -> {
                    need(h, top.status() == BlockStatus.OK, "16e : " + top.status());
                    need(h, over.status() == BlockStatus.OUT_OF_REACH, "17e : " + over.status());
                    need(h, svc(h).ask(p, hub, GOLD, 10).count() == 10, "demande refusée");
                })
                .thenWaitUntil(() -> h.assertTrue(out(hub, GOLD) == 10, "livraison en cours"))
                .thenExecute(() -> TestPlayers.leave(p)).thenSucceed();
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 200)
    public static void warehouse_tells_what_is_missing(GameTestHelper h) {
        build(h, 10);
        RackBlockEntity low = be(h, RACK), high = be(h, RACK.above(9));
        high.handInsert(0, GOLD, 3);
        HubBlockEntity hub = be(h, HUB);
        h.startSequence().thenIdle(5)
                .thenExecute(() -> {
                    WarehouseNet n = svc(h).net(hub);
                    need(h, n != null && n.racks.size() == 10 && n.stock().getOrDefault(GOLD, 0L) == 3, "dix racks collés, un seul câblé");
                    h.setBlock(CABLE, Blocks.AIR);
                }).thenIdle(5)
                .thenExecute(() -> {
                    need(h, svc(h).net(hub).racks.isEmpty() && svc(h).net(hub).stock().isEmpty(), "racks encore vus sans câble");
                    need(h, low.status() == BlockStatus.NO_DATA, "sans données : " + low.status());
                    h.setBlock(CABLE, joined(h, CABLE));
                    h.setBlock(RAIL, Blocks.AIR);
                }).thenIdle(5)
                .thenExecute(() -> {
                    need(h, be(h, GARAGE).status() == BlockStatus.NO_RAIL, "Garage sans rail : " + be(h, GARAGE).status());
                    need(h, low.status() == BlockStatus.NO_RAIL, "rack sans rail : " + low.status());
                }).thenSucceed();
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 200)
    public static void warehouse_never_promises_twice(GameTestHelper h) {
        build(h, 1);
        RackBlockEntity r = be(h, RACK);
        r.handInsert(0, IRON, 64);
        HubBlockEntity hub = be(h, HUB);
        ServerPlayer p = TestPlayers.join(h, "wh_deux");
        h.startSequence().thenIdle(5).thenExecute(() -> {
            need(h, svc(h).ask(p, hub, IRON, 40).count() == 40, "première demande");
            need(h, svc(h).ask(p, hub, IRON, 40).count() == 24, "deuxième demande : le reste seulement");
            need(h, svc(h).ask(p, hub, IRON, 1).count() == 0, "troisième demande : rien");
            need(h, svc(h).handExtract(r, 0, 64) == 0, "la main a pris un objet promis");
            TestPlayers.leave(p);
        }).thenSucceed();
    }

    /** Rail retiré sous un robot chargé, puis Garage démonté avec sa charge et reposé. */
    @GameTest(template = "empty3x3x3", timeoutTicks = 900)
    public static void warehouse_loses_nothing_when_broken(GameTestHelper h) {
        build(h, 2);
        HubBlockEntity hub = be(h, HUB);
        RackBlockEntity a = be(h, RACK), b = be(h, RACK.above());
        drop(h, IRON, 300);
        ItemStack[] kept = {ItemStack.EMPTY};
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(cargo(h, be(h, GARAGE), IRON) == 300, "chargement"))
                .thenExecute(() -> h.setBlock(RAIL, Blocks.AIR)).thenIdle(20)
                .thenExecute(() -> {
                    need(h, cargo(h, be(h, GARAGE), IRON) == 300, "charge perdue avec le rail");
                    BlockPos at = h.absolutePos(GARAGE);
                    h.getLevel().destroyBlock(at, true);
                    for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3))) {
                        if (e.getItem().is(WarehouseContent.GARAGE.get().asItem())) {
                            kept[0] = e.getItem().copy();
                            e.discard();
                        }
                    }
                    need(h, kept[0].hasTag(), "le Garage est tombé sans sa charge");
                    h.setBlock(RAIL, WarehouseContent.RAIL.get());
                    h.setBlock(GARAGE, facing(WarehouseContent.GARAGE.get(), Direction.EAST));
                    CompoundTag t = be(h, GARAGE).saveWithoutMetadata();
                    t.merge(kept[0].getTagElement("BlockEntityTag"));
                    be(h, GARAGE).load(t);
                })
                .thenWaitUntil(() -> h.assertTrue(a.storage().count(IRON) + b.storage().count(IRON) == 300, "rangement après réparation : "
                        + (a.storage().count(IRON) + b.storage().count(IRON))))
                .thenExecute(() -> need(h, hub.takeable(IRON) == 0 && cargo(h, be(h, GARAGE), IRON) == 0, "objets en double"))
                .thenSucceed();
    }

    /** Le chunk du rack est plus vieux que la sauvegarde des robots : le mouvement manquant est rejoué, une seule fois. */
    @GameTest(template = "empty3x3x3", timeoutTicks = 600)
    public static void warehouse_replays_an_older_rack(GameTestHelper h) {
        build(h, 1);
        drop(h, IRON, 100);
        RackBlockEntity r = be(h, RACK);
        CompoundTag[] old = {null};
        h.startSequence().thenIdle(2)
                .thenExecute(() -> old[0] = r.saveWithoutMetadata())
                .thenWaitUntil(() -> h.assertTrue(r.storage().count(IRON) == 100, "rangement"))
                .thenExecute(() -> {
                    r.load(old[0]);
                    need(h, r.storage().isEmpty(), "l'ancien rack est vide");
                    svc(h).loaded(r);
                    need(h, r.storage().count(IRON) == 100, "mouvement non rejoué : " + r.storage().count(IRON));
                    svc(h).loaded(r);
                    need(h, r.storage().count(IRON) == 100, "mouvement rejoué deux fois");
                }).thenSucceed();
    }

    /** Sans courant, le robot travaille quand même, quatre fois plus lentement ; avec, il débite le Garage. */
    @GameTest(template = "empty3x3x3", timeoutTicks = 1200)
    public static void warehouse_works_slowly_without_power(GameTestHelper h) {
        build(h, 1);
        RackBlockEntity r = be(h, RACK);
        GarageBlockEntity g = be(h, GARAGE);
        long[] at = {h.getTick(), 0};
        drop(h, IRON, 10);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(r.storage().count(IRON) == 10, "rangement avec courant"))
                .thenExecute(() -> {
                    at[1] = h.getTick() - at[0];
                    need(h, g.energy() < g.capacity() && !svc(h).porter(g.storeId()).slow, "énergie non débitée");
                }).thenIdle(100)
                .thenExecute(() -> {
                    g.setEnergy(0);
                    at[0] = h.getTick();
                    drop(h, IRON, 10);
                })
                .thenWaitUntil(() -> h.assertTrue(r.storage().count(IRON) == 20, "rangement sans courant"))
                .thenExecute(() -> {
                    long t = h.getTick() - at[0];
                    SkyzerBeyond.LOGGER.info("[Essais] Entrepôt : rangement en {} ticks avec courant, {} sans", at[1], t);
                    need(h, t > 2 * at[1], "pas plus lent sans courant : " + at[1] + " puis " + t);
                }).thenSucceed();
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 100)
    public static void warehouse_full_rack_travels(GameTestHelper h) {
        build(h, 1);
        RackBlockEntity r = be(h, RACK);
        for (int i = 0; i < 4; i++) {
            ItemKey k = ItemKey.of(new ItemStack(new net.minecraft.world.item.Item[] {Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND, Items.ENDER_PEARL}[i]));
            need(h, r.handInsert(i, k, 100_000) == 8L * k.maxStack(), "capacité d'une case de " + k);
        }
        need(h, r.room(ItemKey.of(new ItemStack(Items.DIRT)), 1) == 0, "cinquième type accepté");
        ItemStack item = r.asItem(r.getBlockState().getBlock());
        need(h, RackItem.hasContent(item) && item.getMaxStackSize() == 1 && !item.getItem().canFitInsideContainerItems(), "rack plein en objet");
        need(h, item.getTagElement("BlockEntityTag").toString().length() > 0 && !item.getTagElement("BlockEntityTag").contains("StoreId"), "identifiant emporté");
        ServerPlayer p = TestPlayers.join(h, "wh_rack");
        p.setItemInHand(InteractionHand.MAIN_HAND, item);
        h.setBlock(RACK, Blocks.AIR);
        BlockPos at = h.absolutePos(RACK);
        BlockPlaceContext ctx = new BlockPlaceContext(p, InteractionHand.MAIN_HAND, item, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at.below(), false));
        need(h, ((RackItem) item.getItem()).place(ctx).consumesAction(), "pose refusée");
        RackBlockEntity again = be(h, RACK);
        need(h, again.storage().count(ItemKey.of(new ItemStack(Items.DIAMOND))) == 512, "contenu perdu à la pose");
        need(h, again.storage().count(ItemKey.of(new ItemStack(Items.ENDER_PEARL))) == 128, "perles perdues à la pose");
        ItemStack full = again.asItem(again.getBlockState().getBlock());
        HubMenu menu = new HubMenu(1, p.getInventory(), h.absolutePos(HUB), be(h, HUB));
        need(h, !menu.slots.get(HubBlockEntity.SLOTS).mayPlace(full), "rack plein accepté au dépôt");
        need(h, !menu.slots.get(0).mayPlace(IRON.stack(1)), "objet posé dans le retrait");
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 100)
    public static void warehouse_is_closed_to_strangers(GameTestHelper h) {
        build(h, 1);
        ServerPlayer owner = TestPlayers.join(h, "wh_moi"), other = TestPlayers.join(h, "wh_autre");
        HubBlockEntity hub = be(h, HUB);
        RackBlockEntity r = be(h, RACK);
        hub.setOwner(owner);
        r.setOwner(owner);
        need(h, WarehouseAccess.may(owner, hub) && WarehouseAccess.may(owner, r), "le poseur est refusé");
        need(h, !WarehouseAccess.may(other, hub) && !WarehouseAccess.may(other, r), "un étranger est accepté");
        need(h, !new HubMenu(1, other.getInventory(), h.absolutePos(HUB), hub).stillValid(other), "menu ouvert à un étranger");
        // livraison faite pour le poseur : elle l'attend cinq minutes
        hub.deliverTo(owner.getUUID(), h.getLevel().getGameTime() + 6000);
        hub.move(IRON, 5);
        need(h, hub.keptFrom(0, other.getUUID(), h.getLevel().getGameTime()) && !hub.keptFrom(0, owner.getUUID(), h.getLevel().getGameTime()), "retrait non réservé");
        need(h, !hub.keptFrom(0, other.getUUID(), h.getLevel().getGameTime() + 6001), "retrait réservé pour toujours");
        TestPlayers.leave(owner);
        TestPlayers.leave(other);
        h.succeed();
    }
}
