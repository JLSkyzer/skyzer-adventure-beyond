package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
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
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfItem;
import fr.eriniumgroup.skyzer.warehouse.rack.RackTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import fr.eriniumgroup.skyzer.warehouse.rail.PorterDoorBlock;
import fr.eriniumgroup.skyzer.warehouse.rail.SlopeBlock;
import fr.eriniumgroup.skyzer.warehouse.rail.StraightRailBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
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

    static void need(GameTestHelper h, boolean cond, String msg) {
        if (!cond) {
            h.fail(msg);
        }
    }

    static WarehouseService svc(GameTestHelper h) {
        return WarehouseService.get(h.getLevel().getServer());
    }

    static BlockState facing(Block b, Direction d) {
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

    static BlockState joined(GameTestHelper h, BlockPos pos) {
        return Block.updateFromNeighbourShapes(WarehouseContent.CABLE.get().defaultBlockState(), h.getLevel(), h.absolutePos(pos));
    }

    @SuppressWarnings("unchecked")
    static <T extends WarehouseBlockEntity> T be(GameTestHelper h, BlockPos pos) {
        return (T) h.getBlockEntity(pos);
    }

    private static void drop(GameTestHelper h, ItemKey key, int n) {
        HubBlockEntity hub = be(h, HUB);
        for (int left = n; left > 0; left -= key.maxStack()) {
            need(h, ItemHandlerHelper.insertItem(hub.input(), key.stack(left), false).isEmpty(), "dépôt plein");
        }
    }

    static long out(HubBlockEntity hub, ItemKey key) {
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

    /** Un bloc qui change au-dessus d'un rail ne fait relire l'Entrepôt que s'il ouvre ou ferme le passage. Seul : un autre Entrepôt qui change au même moment repousserait la relecture. */
    @GameTest(batch = "warehouse_reads_again", template = "empty3x3x3", timeoutTicks = 200)
    public static void warehouse_reads_again_only_when_the_way_changes(GameTestHelper h) {
        build(h, 6);
        RackBlockEntity low = be(h, RACK.above(1)), high = be(h, RACK.above(5));
        fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet[] seen = {null};
        h.startSequence().thenIdle(25)
                .thenExecute(() -> {
                    need(h, high.status() == BlockStatus.OK, "départ : " + high.status());
                    seen[0] = svc(h).net(low);
                    for (int i = 0; i < 20; i++) {
                        h.setBlock(RAIL.above(4), i % 2 == 0 ? Blocks.TORCH : Blocks.AIR);
                    }
                    need(h, !seen[0].stale, "une torche ne bouche rien");
                    h.setBlock(RAIL.above(3), Blocks.STONE);
                    need(h, seen[0].stale, "la colonne est bouchée et rien ne le dit");
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    need(h, svc(h).net(low) != seen[0] && high.status() == BlockStatus.OUT_OF_REACH && low.status() == BlockStatus.OK, "pas relu : " + high.status());
                    seen[0] = svc(h).net(low);
                    for (int i = 0; i < 20; i++) {
                        h.setBlock(RAIL.above(5), i % 2 == 0 ? Blocks.STONE : Blocks.AIR);
                        h.setBlock(RAIL.above(3), i % 2 == 0 ? Blocks.REDSTONE_LAMP : Blocks.STONE);
                    }
                    need(h, !seen[0].stale, "au-dessus d'un obstacle, rien ne compte");
                    h.setBlock(RAIL.above(3), Blocks.AIR);
                })
                .thenIdle(3)
                .thenExecute(() -> need(h, svc(h).net(low) == seen[0], "relu trop tôt : une horloge en abuserait"))
                .thenWaitUntil(() -> h.assertTrue(high.status() == BlockStatus.OK, "toujours hors d'atteinte"))
                .thenSucceed();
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
        ItemStack item = r.asItem();
        need(h, ShelfItem.hasContent(item) && item.getMaxStackSize() == 1 && !item.getItem().canFitInsideContainerItems(), "rack plein en objet");
        need(h, item.getTagElement("BlockEntityTag").toString().length() > 0 && !item.getTagElement("BlockEntityTag").contains("StoreId"), "identifiant emporté");
        ServerPlayer p = TestPlayers.join(h, "wh_rack");
        p.setItemInHand(InteractionHand.MAIN_HAND, item);
        h.setBlock(RACK, Blocks.AIR);
        BlockPos at = h.absolutePos(RACK);
        BlockPlaceContext ctx = new BlockPlaceContext(p, InteractionHand.MAIN_HAND, item, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at.below(), false));
        need(h, ((ShelfItem) item.getItem()).place(ctx).consumesAction(), "pose refusée");
        RackBlockEntity again = be(h, RACK);
        need(h, again.storage().count(ItemKey.of(new ItemStack(Items.DIAMOND))) == 512, "contenu perdu à la pose");
        need(h, again.storage().count(ItemKey.of(new ItemStack(Items.ENDER_PEARL))) == 128, "perles perdues à la pose");
        ItemStack full = again.asItem();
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
        need(h, WarehouseAccess.may(owner, hub, WarehouseRight.MANAGE) && WarehouseAccess.may(owner, r, WarehouseRight.MANAGE), "le poseur est refusé");
        need(h, !WarehouseAccess.may(other, hub, WarehouseRight.SEE) && !WarehouseAccess.may(other, r, WarehouseRight.SEE), "un étranger est accepté");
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

    /** Critère 75 : du rack normal au rack de Fusion, kit après kit, sans rien perdre ; un kit qui saute un palier est refusé. */
    @GameTest(template = "empty3x3x3", timeoutTicks = 100)
    public static void warehouse_kits_keep_the_content(GameTestHelper h) {
        build(h, 1);
        ServerPlayer p = TestPlayers.join(h, "wh_kit");
        RackBlockEntity r = be(h, RACK);
        r.setOwner(p);
        need(h, r.handInsert(0, IRON, 512) == 512 && r.handInsert(3, GOLD, 7) == 7, "remplissage");
        java.util.UUID id = r.storeId();
        BlockPos at = h.absolutePos(RACK);
        h.startSequence().thenIdle(5).thenExecute(() -> {
            ServerPlayer other = TestPlayers.join(h, "wh_kit_autre");
            need(h, !kit(h, other, at, RackTier.COPPER), "amélioré par un étranger");
            TestPlayers.leave(other);
            need(h, !kit(h, p, at, RackTier.IRON), "palier sauté");
            for (RackTier t : RackTier.values()) {
                need(h, t == RackTier.BASE || kit(h, p, at, t), "kit refusé : " + t);
                RackBlockEntity now = be(h, RACK);
                need(h, now == r && now.storeId().equals(id) && now.storage().count(0) == 512 && now.storage().count(3) == 7, "contenu changé au palier " + t);
                need(h, now.room(IRON, Long.MAX_VALUE / 4) == 3L * t.stacks() * 64 - 512, "capacité du palier " + t);
                need(h, h.getBlockState(RACK).getValue(WarehouseBlock.FACING) == Direction.SOUTH, "orientation perdue");
            }
        }).thenIdle(5).thenExecute(() -> {
            need(h, svc(h).net(r) != null && svc(h).net(r).stock().getOrDefault(IRON, 0L) == 512, "stock recompté de travers");
            TestPlayers.leave(p);
        }).thenSucceed();
    }

    /** Vrai si le kit a été consommé. */
    private static boolean kit(GameTestHelper h, ServerPlayer p, BlockPos at, RackTier tier) {
        ItemStack kit = new ItemStack(WarehouseContent.kit(tier));
        p.getAbilities().instabuild = false;
        p.setItemInHand(InteractionHand.MAIN_HAND, kit);
        kit.onItemUseFirst(new net.minecraft.world.item.context.UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.SOUTH, at, false)));
        return kit.isEmpty();
    }

    static final BlockPos WEST = new BlockPos(0, 1, 2), EAST = new BlockPos(10, 1, 2), MIDDLE = new BlockPos(5, 1, 3);
    static final net.minecraft.world.item.Item[] GOODS = {Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND, Items.COAL, Items.REDSTONE, Items.OAK_LOG};

    /** Garage, dépôt et rails du rez-de-chaussée, puis une pente, un monte-charge et une porte vers trois racks de plus en plus hauts. */
    private static HubBlockEntity floors(GameTestHelper h) {
        for (int x = 0; x < 11; x++) {
            for (int z = 0; z < 5; z++) {
                h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
        for (BlockPos s : new BlockPos[] {new BlockPos(3, 1, 2), new BlockPos(4, 1, 2), new BlockPos(5, 4, 2), new BlockPos(6, 4, 2), new BlockPos(7, 4, 2)}) {
            h.setBlock(s, Blocks.STONE);
        }
        h.setBlock(new BlockPos(1, 1, 2), WarehouseContent.RAIL.get());
        h.setBlock(new BlockPos(3, 2, 2), WarehouseContent.RAIL.get());
        h.setBlock(new BlockPos(2, 1, 2), WarehouseContent.SLOPE.get().defaultBlockState().setValue(SlopeBlock.FACING, Direction.EAST));
        for (int y = 2; y <= 5; y++) {
            h.setBlock(new BlockPos(4, y, 2), WarehouseContent.LIFT.get());
        }
        h.setBlock(new BlockPos(5, 5, 2), WarehouseContent.RAIL.get());
        h.setBlock(new BlockPos(7, 5, 2), WarehouseContent.RAIL.get());
        BlockState door = WarehouseContent.DOOR.get().defaultBlockState().setValue(PorterDoorBlock.FACING, Direction.EAST);
        h.setBlock(DOOR, door);
        h.setBlock(DOOR.above(), door.setValue(PorterDoorBlock.HALF, DoubleBlockHalf.UPPER));
        h.setBlock(UP_HUB, facing(WarehouseContent.HUB.get(), Direction.SOUTH));
        for (BlockPos r : FLOORS) {
            h.setBlock(r, facing(WarehouseContent.rack(RackTier.BASE), Direction.SOUTH));
        }
        for (BlockPos c : new BlockPos[] {new BlockPos(0, 1, 1), new BlockPos(2, 1, 1), new BlockPos(3, 1, 1), new BlockPos(4, 2, 1), new BlockPos(4, 3, 1),
                new BlockPos(4, 4, 1), new BlockPos(4, 5, 1), new BlockPos(6, 5, 1)}) {
            h.setBlock(c, joined(h, c));
        }
        h.setBlock(WEST, facing(WarehouseContent.GARAGE.get(), Direction.EAST));
        GarageBlockEntity g = be(h, WEST);
        g.setEnergy(g.capacity());
        return be(h, UP_HUB);
    }

    /** Une porte dans un mur ne coupe pas les données : sans cela, la salle derrière serait un autre Entrepôt. */
    @GameTest(template = "empty3x3x3", timeoutTicks = 40)
    public static void warehouse_door_carries_data(GameTestHelper h) {
        BlockPos hub = new BlockPos(0, 1, 1), panel = new BlockPos(2, 1, 1), door = new BlockPos(1, 1, 1);
        h.setBlock(hub, facing(WarehouseContent.HUB.get(), Direction.WEST));
        h.setBlock(panel, facing(WarehouseContent.PANEL.get(), Direction.EAST));
        BlockState d = WarehouseContent.DOOR.get().defaultBlockState();
        h.setBlock(door.below(), Blocks.STONE); // sans sol, la porte tombe
        h.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    need(h, svc(h).net(be(h, hub)) != svc(h).net(be(h, panel)), "deux Entrepôts");
                    h.setBlock(door, d);
                    h.setBlock(door.above(), d.setValue(PorterDoorBlock.HALF, DoubleBlockHalf.UPPER));
                })
                .thenIdle(5)
                .thenExecute(() -> need(h, svc(h).net(be(h, hub)) != null && svc(h).net(be(h, hub)) == svc(h).net(be(h, panel)), "la porte coupe les données"))
                .thenSucceed();
    }

    private static final BlockPos UP_HUB = new BlockPos(1, 1, 1), DOOR = new BlockPos(6, 5, 2);
    private static final BlockPos[] FLOORS = {new BlockPos(3, 2, 1), new BlockPos(5, 5, 1), new BlockPos(7, 5, 1)};

    /** Le Porteur range à trois étages : il monte la pente, prend le monte-charge, passe la porte, et rentre chez lui. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_porter_reaches_every_floor(GameTestHelper h) {
        HubBlockEntity hub = floors(h);
        net.minecraft.world.item.Item[] kinds = {Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND, Items.COAL, Items.REDSTONE, Items.OAK_LOG, Items.STICK, Items.APPLE,
                Items.STRING, Items.BONE};
        for (net.minecraft.world.item.Item i : kinds) {
            need(h, ItemHandlerHelper.insertItem(hub.input(), new ItemStack(i, 64), false).isEmpty(), "dépôt plein");
        }
        int[] widest = {0};
        double[] top = {0};
        h.onEachTick(() -> {
            Porter p = svc(h).porter(be(h, WEST).storeId());
            var pose = p.motion.at(svc(h).now());
            double x = pose.x() - h.absolutePos(BlockPos.ZERO).getX();
            int slide = h.getBlockState(DOOR).getValue(PorterDoorBlock.SLIDE);
            widest[0] = Math.max(widest[0], slide);
            top[0] = Math.max(top[0], pose.y() - h.absolutePos(BlockPos.ZERO).getY());
            need(h, x < 5.7 || x > 7.3 || slide == PorterDoorBlock.OPEN, "le Porteur traverse une porte ouverte à " + slide + " sur 3");
        });
        h.startSequence()
                .thenWaitUntil(() -> {
                    long n = 0;
                    for (BlockPos r : FLOORS) {
                        RackBlockEntity rack = be(h, r);
                        for (net.minecraft.world.item.Item i : kinds) {
                            n += rack.storage().count(ItemKey.of(new ItemStack(i)));
                        }
                    }
                    h.assertTrue(n == 640, "rangement en cours : " + n);
                })
                .thenWaitUntil(() -> h.assertTrue(svc(h).porter(be(h, WEST).storeId()).cell().equals(WarehouseNet.cell(h.absolutePos(WEST))), "retour au Garage"))
                .thenWaitUntil(() -> h.assertTrue(h.getBlockState(DOOR).getValue(PorterDoorBlock.SLIDE) == 0, "la porte se referme"))
                .thenExecute(() -> {
                    need(h, Math.abs(top[0] - 5) < 0.01, "monté seulement à " + top[0]);
                    need(h, widest[0] == PorterDoorBlock.OPEN, "la porte ne s'est pas ouverte");
                }).thenSucceed();
    }

    /** Un feu rouge retient le Porteur ; un sens unique sans retour interdit le rack, et le dit. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 1200)
    public static void warehouse_signals_and_one_way_rails(GameTestHelper h) {
        for (int x = 0; x < 6; x++) {
            for (int z = 0; z < 5; z++) {
                h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
        BlockPos gate = new BlockPos(2, 1, 2), rack = new BlockPos(3, 1, 1), power = new BlockPos(2, 1, 3);
        h.setBlock(new BlockPos(1, 1, 2), WarehouseContent.RAIL.get());
        h.setBlock(new BlockPos(3, 1, 2), WarehouseContent.RAIL.get());
        h.setBlock(gate, WarehouseContent.SIGNAL.get().defaultBlockState().setValue(StraightRailBlock.FACING, Direction.EAST));
        h.setBlock(power, Blocks.REDSTONE_BLOCK);
        h.setBlock(UP_HUB, facing(WarehouseContent.HUB.get(), Direction.SOUTH));
        h.setBlock(rack, facing(WarehouseContent.rack(RackTier.BASE), Direction.SOUTH));
        for (BlockPos c : new BlockPos[] {new BlockPos(0, 1, 1), new BlockPos(2, 1, 1)}) {
            h.setBlock(c, joined(h, c));
        }
        h.setBlock(WEST, facing(WarehouseContent.GARAGE.get(), Direction.EAST));
        GarageBlockEntity g = be(h, WEST);
        g.setEnergy(g.capacity());
        HubBlockEntity hub = be(h, UP_HUB);
        need(h, ItemHandlerHelper.insertItem(hub.input(), new ItemStack(Items.IRON_INGOT, 64), false).isEmpty(), "dépôt plein");
        h.startSequence()
                .thenIdle(200)
                .thenExecute(() -> {
                    need(h, h.getBlockState(gate).getValue(StraightRailBlock.RED), "le feu est resté vert");
                    need(h, cargo(h, g, IRON) == 64, "le Porteur devrait attendre au feu, chargé");
                    need(h, svc(h).porter(g.storeId()).waiting, "il ne dit pas qu'il attend");
                    h.setBlock(power, Blocks.AIR);
                })
                .thenWaitUntil(() -> h.assertTrue(((RackBlockEntity) be(h, rack)).storage().count(IRON) == 64, "rangement en cours"))
                .thenWaitUntil(() -> h.assertTrue(svc(h).porter(g.storeId()).cell().equals(WarehouseNet.cell(h.absolutePos(WEST))), "retour au Garage"))
                .thenExecute(() -> h.setBlock(gate, WarehouseContent.ONE_WAY.get().defaultBlockState().setValue(StraightRailBlock.FACING, Direction.EAST)))
                .thenIdle(5)
                .thenExecute(() -> need(h, be(h, rack).status() == BlockStatus.NO_RETURN, "état annoncé : " + be(h, rack).status()))
                .thenSucceed();
    }

    /** Une voie unique de neuf rails : un Garage à chaque bout, dix-huit racks d'un côté, un Hub au milieu de l'autre. */
    static HubBlockEntity lane(GameTestHelper h) {
        for (int x = 0; x < 11; x++) {
            for (int z = 0; z < 5; z++) {
                h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
        for (int x = 1; x < 10; x++) {
            h.setBlock(new BlockPos(x, 1, 1), facing(WarehouseContent.rack(RackTier.BASE), Direction.SOUTH));
            h.setBlock(new BlockPos(x, 2, 1), facing(WarehouseContent.rack(RackTier.BASE), Direction.SOUTH));
            h.setBlock(new BlockPos(x, 1, 2), WarehouseContent.RAIL.get());
        }
        h.setBlock(MIDDLE, facing(WarehouseContent.HUB.get(), Direction.NORTH));
        for (int x = 0; x < 5; x++) {
            h.setBlock(new BlockPos(x, 1, 3), joined(h, new BlockPos(x, 1, 3)));
        }
        for (int x : new int[] {0, 10}) {
            h.setBlock(new BlockPos(x, 1, 1), joined(h, new BlockPos(x, 1, 1)));
        }
        h.setBlock(WEST, facing(WarehouseContent.GARAGE.get(), Direction.EAST));
        h.setBlock(EAST, facing(WarehouseContent.GARAGE.get(), Direction.WEST));
        for (BlockPos g : new BlockPos[] {WEST, EAST}) {
            GarageBlockEntity garage = be(h, g);
            garage.setEnergy(garage.capacity());
        }
        return be(h, MIDDLE);
    }

    static long inRacks(GameTestHelper h, ItemKey key) {
        WarehouseNet n = svc(h).net(be(h, MIDDLE));
        return n == null ? 0 : n.racks.stream().mapToLong(r -> r.shelf().count(key)).sum();
    }

    /** Critère 87 en petit : deux Porteurs, une voie unique, un rangement puis des demandes, jamais l'un dans l'autre. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_two_porters_share_one_lane(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        ServerPlayer p = TestPlayers.join(h, "wh_voie");
        for (net.minecraft.world.item.Item i : GOODS) {
            need(h, ItemHandlerHelper.insertItem(hub.input(), new ItemStack(i, 64), false).isEmpty(), "dépôt plein");
            need(h, ItemHandlerHelper.insertItem(hub.input(), new ItemStack(i, 64), false).isEmpty(), "dépôt plein");
        }
        boolean[] worked = {false, false};
        double[] near = {99};
        h.onEachTick(() -> {
            Porter a = svc(h).porter(be(h, WEST).storeId()), b = svc(h).porter(be(h, EAST).storeId());
            long now = svc(h).now();
            near[0] = Math.min(near[0], Math.abs(a.motion.at(now).x() - b.motion.at(now).x()));
            need(h, near[0] > 0.9, "deux Porteurs l'un dans l'autre : " + near[0]);
            worked[0] |= !a.cargo.isEmpty();
            worked[1] |= !b.cargo.isEmpty();
            for (net.minecraft.world.item.Item i : GOODS) {
                ItemKey k = ItemKey.of(new ItemStack(i));
                long n = inRacks(h, k) + hub.takeable(k) + out(hub, k) + a.cargo.getOrDefault(k, 0L) + b.cargo.getOrDefault(k, 0L);
                if (svc(h).net(hub) != null && n != 128) {
                    h.fail(k + " : " + n + " au lieu de 128 ; racks " + svc(h).net(hub).racks.size() + ", au retrait " + out(hub, k) + ", portés " + a.cargo + b.cargo);
                }
            }
        });
        h.startSequence()
                .thenWaitUntil(() -> {
                    for (net.minecraft.world.item.Item i : GOODS) {
                        h.assertTrue(inRacks(h, ItemKey.of(new ItemStack(i))) == 128, "rangement en cours");
                    }
                })
                .thenExecute(() -> {
                    need(h, worked[0] && worked[1], "un seul Porteur a travaillé");
                    for (net.minecraft.world.item.Item i : GOODS) {
                        need(h, svc(h).ask(p, hub, ItemKey.of(new ItemStack(i)), 100).count() == 100, "demande refusée");
                    }
                })
                .thenWaitUntil(() -> {
                    for (net.minecraft.world.item.Item i : GOODS) {
                        h.assertTrue(out(hub, ItemKey.of(new ItemStack(i))) == 100, "livraison en cours");
                    }
                })
                .thenWaitUntil(() -> {
                    for (BlockPos g : new BlockPos[] {WEST, EAST}) {
                        h.assertTrue(svc(h).porter(be(h, g).storeId()).cell().equals(WarehouseNet.cell(h.absolutePos(g))), "retour au Garage");
                    }
                })
                .thenExecute(() -> {
                    need(h, svc(h).net(hub).traffic.forced() == 0, "passage en force");
                    SkyzerBeyond.LOGGER.info("[Essais] Entrepôt : deux Porteurs sur une voie en {} ticks, au plus près {} bloc", h.getTick(), near[0]);
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Un Garage retiré pendant que son Porteur occupe la voie : elle est rendue, l'autre finit seul. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 3000)
    public static void warehouse_lane_is_free_once_a_garage_goes(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        // le Hub et les racks restent reliés sans passer par le Garage de l'ouest
        for (int z = 1; z < 4; z++) {
            h.setBlock(new BlockPos(0, 2, z), joined(h, new BlockPos(0, 2, z)));
        }
        ItemKey iron = ItemKey.of(new ItemStack(Items.IRON_INGOT)), coal = ItemKey.of(new ItemStack(Items.COAL));
        ItemHandlerHelper.insertItem(hub.input(), iron.stack(64), false);
        ItemHandlerHelper.insertItem(hub.input(), coal.stack(64), false);
        BlockPos[] gone = {null};
        h.startSequence()
                .thenWaitUntil(() -> {
                    for (BlockPos g : new BlockPos[] {WEST, EAST}) {
                        Porter r = svc(h).porter(be(h, g).storeId());
                        gone[0] = r.path.size() > 2 && r.cargo.isEmpty() ? g : gone[0];
                    }
                    h.assertTrue(gone[0] != null, "aucun Porteur en route");
                })
                .thenExecute(() -> h.setBlock(gone[0], Blocks.AIR))
                .thenWaitUntil(() -> h.assertTrue(inRacks(h, iron) == 64 && inRacks(h, coal) == 64, "rangement par le Porteur restant"))
                .thenExecute(() -> need(h, svc(h).net(hub).traffic.forced() == 0, "passage en force"))
                .thenSucceed();
    }
}
