package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.vigie.VigieBlockEntity;
import fr.eriniumgroup.skyzer.vigie.VigieContent;
import fr.eriniumgroup.skyzer.vigie.logic.Watch;
import fr.eriniumgroup.skyzer.vigie.logic.WatchedItem;
import fr.eriniumgroup.skyzer.warehouse.Guest;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.warehouse.craft.Card;
import fr.eriniumgroup.skyzer.warehouse.craft.Cards;
import fr.eriniumgroup.skyzer.warehouse.craft.Cause;
import fr.eriniumgroup.skyzer.warehouse.craft.CouplerBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.CraftHandlers;
import fr.eriniumgroup.skyzer.warehouse.craft.OutputBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.OutputMenu;
import fr.eriniumgroup.skyzer.warehouse.hub.HubBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.hub.HubHandlers;
import fr.eriniumgroup.skyzer.warehouse.hub.HubMenu;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import fr.eriniumgroup.skyzer.warehouse.net.BlockStatus;
import fr.eriniumgroup.skyzer.warehouse.net.CableBlock;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlock;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.trip.Trip;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.packet.C2SWebAction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static fr.eriniumgroup.skyzer.gametest.WarehouseCraftGameTests.A;
import static fr.eriniumgroup.skyzer.gametest.WarehouseCraftGameTests.OUT;
import static fr.eriniumgroup.skyzer.gametest.WarehouseCraftGameTests.STOCK;
import static fr.eriniumgroup.skyzer.gametest.WarehouseCraftGameTests.card;
import static fr.eriniumgroup.skyzer.gametest.WarehouseCraftGameTests.coupler;
import static fr.eriniumgroup.skyzer.gametest.WarehouseCraftGameTests.key;
import static fr.eriniumgroup.skyzer.gametest.WarehouseCraftGameTests.orders;
import static fr.eriniumgroup.skyzer.gametest.WarehouseCraftGameTests.place;
import static fr.eriniumgroup.skyzer.gametest.WarehouseCraftGameTests.stock;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.EAST;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.MIDDLE;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.WEST;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.be;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.facing;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.inRacks;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.joined;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.lane;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.need;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.svc;

/** Corrections de l'audit : droits, pannes isolées, blocages, et les réglages ajoutés aux blocs existants. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WarehouseAuditGameTests {

    private static final ItemKey IRON = key(Items.IRON_INGOT), GOLD = key(Items.GOLD_INGOT), DIRT = key(Items.DIRT), BLOCK = key(Items.IRON_BLOCK), DIAMOND = key(Items.DIAMOND);
    private static final BlockPos CABLE = new BlockPos(4, 1, 3), PORT = new BlockPos(6, 1, 3), PORT2 = new BlockPos(8, 1, 3);

    private WarehouseAuditGameTests() {}

    /** Clic de cet objet sur ce bloc, à ce décalage du centre, avant que le bloc ne réponde. */
    private static void click(GameTestHelper h, ServerPlayer p, ItemStack held, BlockPos at, Vec3 off, boolean shift) {
        p.setItemInHand(InteractionHand.MAIN_HAND, held);
        p.setShiftKeyDown(shift);
        BlockPos abs = h.absolutePos(at);
        held.onItemUseFirst(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(abs).add(off), Direction.UP, abs, false)));
        p.setShiftKeyDown(false);
    }

    private static void act(ServerPlayer p, String screen, String action, String json) {
        WebActionRouter.dispatch(p, new C2SWebAction(screen, action, json.replace('\'', '"')));
    }

    private static ServerPlayer at(GameTestHelper h, String name, BlockPos near) {
        ServerPlayer p = TestPlayers.join(h, name);
        Vec3 v = Vec3.atBottomCenterOf(h.absolutePos(near.above()));
        p.moveTo(v.x, v.y, v.z);
        return p;
    }

    private static PortBlockEntity port(GameTestHelper h, BlockPos at) {
        h.setBlock(at, facing(WarehouseContent.IMPORTER.get(), Direction.NORTH).setValue(PortBlock.TO, Direction.SOUTH));
        return be(h, at);
    }

    // ---------------------------------------------------------------- Clé de réglage

    /** Un côté fermé sépare ce qui se touche, se voit, se rouvre, et s'oublie avec le bloc. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 400)
    public static void warehouse_closed_side_splits_the_network(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        ServerPlayer p = at(h, "wa_cle", CABLE);
        ItemStack tuner = new ItemStack(WarehouseContent.TUNER.get());
        Vec3 east = new Vec3(.3, 0, 0);
        h.startSequence().thenIdle(5)
                .thenExecute(() -> {
                    need(h, svc(h).net(hub).racks.size() == 18, "départ : " + svc(h).net(hub).racks.size());
                    click(h, p, tuner, CABLE, east, false);
                    need(h, !h.getBlockState(CABLE).getValue(CableBlock.EAST) && h.getBlockState(CABLE).getValue(CableBlock.WEST), "le raccord fermé se voit encore");
                }).thenIdle(5)
                .thenExecute(() -> {
                    need(h, svc(h).net(hub) == null || svc(h).net(hub).racks.isEmpty(), "toujours relié");
                    // un bloc voisin qui change ne rouvre rien
                    h.setBlock(CABLE.south(), Blocks.STONE);
                    need(h, !h.getBlockState(CABLE).getValue(CableBlock.EAST), "rouvert par un voisin");
                    click(h, p, tuner, CABLE, east, false);
                    need(h, h.getBlockState(CABLE).getValue(CableBlock.EAST), "le raccord rouvert ne se voit pas");
                }).thenIdle(5)
                .thenExecute(() -> {
                    need(h, svc(h).net(hub).racks.size() == 18, "pas relié : " + svc(h).net(hub).racks.size());
                    click(h, p, tuner, CABLE, east, false);
                    h.setBlock(CABLE, Blocks.AIR);
                    h.setBlock(CABLE, joined(h, CABLE));
                }).thenIdle(5)
                .thenExecute(() -> {
                    need(h, h.getBlockState(CABLE).getValue(CableBlock.EAST) && svc(h).net(hub).racks.size() == 18, "un câble neuf garde le côté fermé de l'ancien");
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Un port accepte un mod entier ou un groupe ; la clé recopie tous ses réglages sur un autre. */
    @GameTest(template = "empty11x3x5")
    public static void warehouse_port_settings_travel(GameTestHelper h) {
        lane(h);
        PortBlockEntity a = port(h, PORT), b = port(h, PORT2);
        IItemHandler in = a.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).resolve().orElseThrow();
        ItemStack oak = new ItemStack(Items.OAK_LOG), birch = new ItemStack(Items.BIRCH_LOG), iron = new ItemStack(Items.IRON_INGOT);
        need(h, a.choose(oak) && in.isItemValid(0, oak) && !in.isItemValid(0, birch), "le même objet seulement");
        a.setHow(0, "#minecraft:logs");
        need(h, in.isItemValid(0, birch) && !in.isItemValid(0, iron), "le groupe");
        a.setHow(0, "#forge:ingots");
        need(h, a.how(0).equals("#minecraft:logs"), "un groupe où l'objet n'est pas a été pris");
        a.setHow(0, "@minecraft");
        need(h, in.isItemValid(0, iron) && !in.isItemValid(0, new ItemStack(WarehouseContent.TUNER.get())), "le mod");
        a.setKeep(12);
        a.setUpTo(500);
        ServerPlayer p = at(h, "wa_copie", PORT);
        ItemStack tuner = new ItemStack(WarehouseContent.TUNER.get());
        click(h, p, tuner, PORT2, Vec3.ZERO, false);
        need(h, b.filter().getStackInSlot(0).isEmpty(), "rien n'était copié");
        click(h, p, tuner, PORT, Vec3.ZERO, true);
        click(h, p, tuner, PORT2, Vec3.ZERO, false);
        need(h, b.settings().equals(a.settings()) && b.keep() == 12 && b.how(0).equals("@minecraft"), "collé : " + b.settings());
        a.filter().setStackInSlot(0, iron);
        need(h, a.how(0).isEmpty(), "un autre objet garde le réglage de l'ancien");
        TestPlayers.leave(p);
        h.succeed();
    }

    // ---------------------------------------------------------------- Hub et Terminal

    /** « Tout », « Déjà en stock » et « Ranger » : la barre ne bouge pas, et rien ne se perd. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 2000)
    public static void warehouse_hub_buttons_move_whole_bags(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        stock(h, 0, IRON, 10);
        ServerPlayer p = at(h, "wa_sac", MIDDLE);
        h.startSequence().thenIdle(5)
                .thenExecute(() -> {
                    p.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 5));
                    p.getInventory().setItem(9, new ItemStack(Items.IRON_INGOT, 64));
                    p.getInventory().setItem(10, new ItemStack(Items.DIRT, 7));
                    HubHandlers.open(p, hub);
                    act(p, HubMenu.SCREEN, "store", "{'known':true}");
                    need(h, Bins.count(hub.input(), IRON) == 64 && Bins.count(hub.input(), DIRT) == 0 && p.getInventory().getItem(10).getCount() == 7, "déjà en stock : " + Bins.content(hub.input()));
                    act(p, HubMenu.SCREEN, "store", "{}");
                    need(h, Bins.count(hub.input(), DIRT) == 7 && p.getInventory().getItem(10).isEmpty() && p.getInventory().getItem(0).getCount() == 5, "tout");
                    // une pile promise à quelqu'un d'autre ne se range pas
                    long now = h.getLevel().getGameTime();
                    hub.deliverTo(UUID.randomUUID(), now + 1000);
                    hub.move(GOLD, 3);
                    hub.deliverTo(null, 0);
                    hub.move(DIAMOND, 4);
                    need(h, hub.output().stale(1, now + 200, 200) && !hub.output().stale(0, now + 200, 200) && !hub.output().stale(1, now + 100, 200), "oublié trop tôt");
                    act(p, HubMenu.SCREEN, "tidy", "{}");
                    need(h, Bins.count(hub.output(), DIAMOND) == 0 && Bins.count(hub.output(), GOLD) == 3, "rangé : " + Bins.content(hub.output()));
                })
                .thenWaitUntil(() -> h.assertTrue(inRacks(h, IRON) == 74 && inRacks(h, DIRT) == 7 && inRacks(h, DIAMOND) == 4, "rangement en cours"))
                .thenExecute(() -> {
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Ce qu'on a fait fabriquer attend au Terminal celui qui l'a demandé, même après une sauvegarde. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 3000)
    public static void warehouse_crafts_wait_for_whoever_asked(GameTestHelper h) {
        lane(h);
        place(h, WarehouseContent.CRAFT_STATION.get(), A);
        OutputBlockEntity out = place(h, WarehouseContent.OUTPUT.get(), OUT);
        stock(h, 0, IRON, 18);
        ServerPlayer p = at(h, "wa_mien", OUT), other = at(h, "wa_autre", OUT);
        Card<ItemKey> compact = Cards.table(h.getLevel(), Collections.nCopies(9, IRON));
        h.startSequence().thenIdle(5)
                .thenExecute(() -> need(h, svc(h).order(p, be(h, MIDDLE), compact, 2).count() == 2, "commande refusée"))
                .thenWaitUntil(() -> h.assertTrue(Bins.count(out.bin(), BLOCK) == 2, "en cours"))
                .thenExecute(() -> {
                    for (int i = 0; i < 2; i++) {
                        need(h, !new OutputMenu(1, other.getInventory(), h.absolutePos(OUT), out).slots.get(0).mayPickup(other), "un autre peut le prendre");
                        need(h, new OutputMenu(1, p.getInventory(), h.absolutePos(OUT), out).slots.get(0).mayPickup(p), "il ne peut pas prendre");
                        out.load(out.saveWithoutMetadata());
                    }
                    need(h, !out.bin().keptFrom(0, other.getUUID(), h.getLevel().getGameTime() + 1_000_000), "gardé pour toujours");
                    TestPlayers.leave(p);
                    TestPlayers.leave(other);
                }).thenSucceed();
    }

    // ---------------------------------------------------------------- Panneau

    /** Stock minimum par lots : il en refait cinq d'un coup, pas un seul. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 6000)
    public static void warehouse_minimum_refills_by_batch(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        place(h, WarehouseContent.CRAFT_STATION.get(), A);
        stock(h, 0, IRON, 90);
        ServerPlayer p = at(h, "wa_lots", MIDDLE);
        long[] most = {0};
        h.onEachTick(() -> most[0] = svc(h).net(hub) == null ? 0 : Math.max(most[0], orders(h).stream().filter(o -> o.card.result().key().equals(BLOCK)).mapToLong(o -> o.wanted()).max().orElse(0)));
        h.startSequence().thenIdle(5)
                .thenExecute(() -> {
                    need(h, svc(h).rule(p, hub, BLOCK, 1, 5, false), "règle refusée");
                    need(h, svc(h).rules(svc(h).net(hub)).get(0).batch() == 5, "lot non gardé");
                })
                .thenWaitUntil(() -> h.assertTrue(inRacks(h, BLOCK) == 5 && orders(h).isEmpty(), "blocs : " + inRacks(h, BLOCK)))
                .thenExecute(() -> {
                    need(h, most[0] == 5, "commande de " + most[0]);
                    svc(h).rule(p, hub, BLOCK, 0, false);
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Un couloir « d'abord » reçoit tout, un couloir « en dernier » rien tant qu'il reste de la place ailleurs. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 3000)
    public static void warehouse_aisles_fill_in_the_given_order(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        for (int y = 1; y < 3; y++) {
            h.setBlock(new BlockPos(5, y, 1), Blocks.AIR);
        }
        h.setBlock(new BlockPos(5, 1, 1), WarehouseContent.RAIL.get());
        for (int pass = 0; pass < 2; pass++) {
            for (int x = 4; x < 7; x++) {
                h.setBlock(new BlockPos(x, 3, 1), joined(h, new BlockPos(x, 3, 1)));
            }
        }
        for (BlockPos g : new BlockPos[] {WEST, EAST}) {
            GarageBlockEntity garage = be(h, g);
            garage.setDuty(garage.duty().withJobs(true, true, false)); // sans tri : on regarde seulement où l'on range
        }
        ShelfBlockEntity far = be(h, new BlockPos(9, 1, 1)), near = be(h, new BlockPos(4, 1, 1));
        need(h, near.handInsert(0, IRON, 5) == 5, "remplissage");
        int[] aisle = new int[2];
        h.startSequence().thenIdle(25)
                .thenExecute(() -> {
                    WarehouseNet n = svc(h).net(hub);
                    aisle[0] = n.aisles().get(far.storeId());
                    aisle[1] = n.aisles().get(near.storeId());
                    need(h, aisle[0] != aisle[1], "un seul couloir");
                    far.setPriority(1);
                    n.reordered();
                    ItemHandlerHelper.insertItem(hub.input(), IRON.stack(64), false);
                })
                .thenWaitUntil(() -> h.assertTrue(inRacks(h, IRON) == 69, "rangement en cours"))
                .thenExecute(() -> {
                    WarehouseNet n = svc(h).net(hub);
                    need(h, n.racks.stream().filter(r -> n.aisles().get(r.storeId()) == aisle[0]).mapToLong(r -> r.shelf().count(IRON)).sum() == 64, "pas dans le couloir choisi");
                    far.load(far.saveWithoutMetadata());
                    need(h, far.priority() == 1, "ordre perdu à la sauvegarde");
                    far.setPriority(-1);
                    n.reordered();
                    ItemHandlerHelper.insertItem(hub.input(), GOLD.stack(64), false);
                })
                .thenWaitUntil(() -> h.assertTrue(inRacks(h, GOLD) == 64, "rangement en cours"))
                .thenExecute(() -> {
                    WarehouseNet n = svc(h).net(hub);
                    need(h, n.racks.stream().filter(r -> n.aisles().get(r.storeId()) == aisle[0]).mapToLong(r -> r.shelf().count(GOLD)).sum() == 0, "rangé dans le couloir à remplir en dernier");
                }).thenSucceed();
    }

    // ---------------------------------------------------------------- Vigie

    /** La Vigie lit le remplissage, l'énergie et les fabrications bloquées comme un stock. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 3000)
    public static void warehouse_vigie_watches_the_warehouse_itself(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        coupler(h, Blocks.BLAST_FURNACE);
        stock(h, 0, DIRT, 10);
        ((net.minecraft.world.Container) h.getBlockEntity(A.south())).setItem(0, new ItemStack(Items.SAND)); // elle refusera la terre
        BlockPos at = MIDDLE.south();
        h.setBlock(at, VigieContent.STOCK_WATCHER.get());
        VigieBlockEntity v = (VigieBlockEntity) h.getBlockEntity(at);
        ServerPlayer p = at(h, "wa_vigie", MIDDLE);
        h.startSequence().thenIdle(5)
                .thenExecute(() -> {
                    need(h, v.stockSource().online(), "Vigie hors ligne");
                    need(h, read(v, Watch.ENERGY) >= 99 && read(v, Watch.FILL) >= 0 && read(v, Watch.FILL) < 10 && read(v, Watch.STUCK) == 0,
                            "départ : " + read(v, Watch.ENERGY) + ", " + read(v, Watch.FILL) + ", " + read(v, Watch.STUCK));
                    for (BlockPos g : new BlockPos[] {WEST, EAST}) {
                        GarageBlockEntity garage = be(h, g);
                        garage.setEnergy(garage.capacity() / 4);
                    }
                    need(h, read(v, Watch.ENERGY) >= 24 && read(v, Watch.ENERGY) <= 25, "au quart : " + read(v, Watch.ENERGY));
                    need(h, svc(h).order(p, hub, card("minecraft:blast_furnace", DIRT, DIAMOND), 1).count() == 1, "commande refusée");
                })
                .thenWaitUntil(() -> h.assertTrue(read(v, Watch.STUCK) == 1, "cause : " + orders(h).get(0).cause))
                .thenExecute(() -> {
                    svc(h).cancelOrder(svc(h).net(hub), orders(h).get(0).id);
                    need(h, read(v, Watch.STUCK) == 0, "une commande annulée compte encore");
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    private static long read(VigieBlockEntity v, Watch w) {
        return v.stockSource().count(new WatchedItem(w.id, Optional.empty(), false));
    }

    // ---------------------------------------------------------------- droits

    /** Arrêter la commande d'un autre demande le droit de fabriquer, et casser un rack plein celui de prendre. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 1000)
    public static void warehouse_guests_cannot_stop_orders_nor_carry_racks_away(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        OutputBlockEntity out = place(h, WarehouseContent.OUTPUT.get(), OUT);
        ServerPlayer owner = at(h, "wa_hote", OUT), guest = at(h, "wa_invite", OUT);
        need(h, svc(h).welcome(owner.getUUID(), new Guest(guest.getUUID(), "wa_invite", Guest.START).with(WarehouseRight.TAKE, false)), "ajout refusé");
        place(h, WarehouseContent.CRAFT_STATION.get(), A);
        RackBlockEntity rack = be(h, STOCK);
        stock(h, 0, IRON, 8); // pas de quoi faire un bloc : la commande attend
        h.startSequence().thenIdle(5)
                .thenExecute(() -> {
                    svc(h).net(hub).stores.values().forEach(b -> b.setOwner(owner));
                    need(h, svc(h).order(owner, hub, Cards.table(h.getLevel(), Collections.nCopies(9, IRON)), 2).count() == 2, "commande refusée");
                    String id = "{'id':'" + orders(h).get(0).id + "'}";
                    CraftHandlers.openOutput(guest, out);
                    need(h, guest.containerMenu instanceof OutputMenu, "le Terminal ne s'ouvre pas");
                    act(guest, OutputMenu.SCREEN, "stop", id);
                    need(h, !orders(h).get(0).cancelled, "un invité arrête la commande");
                    CraftHandlers.openOutput(owner, out);
                    act(owner, OutputMenu.SCREEN, "stop", id);
                    need(h, orders(h).isEmpty() || orders(h).get(0).cancelled, "le propriétaire ne peut pas l'arrêter");
                    guest.gameMode.destroyBlock(h.absolutePos(STOCK));
                    need(h, h.getBlockState(STOCK).is(rack.getBlockState().getBlock()) && rack.storage().count(IRON) == 8, "rack emporté avec ce qu'il contient");
                    svc(h).welcome(owner.getUUID(), svc(h).guest(owner.getUUID(), guest.getUUID()).with(WarehouseRight.TAKE, true));
                    guest.gameMode.destroyBlock(h.absolutePos(STOCK));
                    need(h, h.getBlockState(STOCK).isAir(), "avec le droit de prendre, il ne peut pas");
                    svc(h).expel(owner.getUUID(), guest.getUUID());
                    TestPlayers.leave(owner);
                    TestPlayers.leave(guest);
                }).thenSucceed();
    }

    /** En terrain libre, un inconnu ne se branche pas ; deux amis qui se laissent régler partagent. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 600)
    public static void warehouse_strangers_stay_out(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        ServerPlayer owner = at(h, "wa_chez", MIDDLE), other = at(h, "wa_voisin", MIDDLE);
        OutputBlockEntity spy = place(h, WarehouseContent.OUTPUT.get(), OUT);
        h.startSequence().thenIdle(5)
                .thenExecute(() -> {
                    svc(h).net(hub).stores.values().forEach(b -> b.setOwner(owner));
                    spy.setOwner(other);
                    touch(h);
                }).thenIdle(5)
                .thenExecute(() -> {
                    need(h, svc(h).net(hub).outputs.isEmpty() && svc(h).net(hub).racks.size() == 18, "l'inconnu est branché");
                    need(h, spy.status() == BlockStatus.STRANGER, "état : " + spy.status());
                    svc(h).welcome(owner.getUUID(), new Guest(other.getUUID(), "wa_voisin", Guest.START).with(WarehouseRight.MANAGE, true));
                    touch(h);
                }).thenIdle(25)
                .thenExecute(() -> {
                    need(h, svc(h).net(hub).outputs.isEmpty(), "un seul des deux a donné son accord");
                    svc(h).welcome(other.getUUID(), new Guest(owner.getUUID(), "wa_chez", Guest.START).with(WarehouseRight.MANAGE, true));
                    touch(h);
                }).thenIdle(25)
                .thenExecute(() -> {
                    need(h, svc(h).net(hub).outputs.size() == 1 && spy.status() != BlockStatus.STRANGER, "deux amis séparés : " + spy.status());
                    svc(h).expel(owner.getUUID(), other.getUUID());
                    svc(h).expel(other.getUUID(), owner.getUUID());
                    TestPlayers.leave(owner);
                    TestPlayers.leave(other);
                }).thenSucceed();
    }

    /** Fait relire l'Entrepôt. */
    private static void touch(GameTestHelper h) {
        fr.eriniumgroup.skyzer.warehouse.WarehouseService.changed(h.getLevel(), h.absolutePos(MIDDLE));
    }

    // ---------------------------------------------------------------- pannes et blocages

    /** Un bloc voisin qui plante ne met de côté que le port qui lui parle. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 1000)
    public static void warehouse_one_broken_neighbour_stops_only_its_port(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        PortBlockEntity port = port(h, PORT);
        h.setBlock(PORT.south(), Blocks.CHEST);
        BlockPos abs = h.absolutePos(PORT.south());
        h.getLevel().setBlockEntity(new ChestBlockEntity(abs, h.getBlockState(PORT.south())) {
            @Override
            public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
                throw new IllegalStateException("essai : machine en panne");
            }
        });
        ItemHandlerHelper.insertItem(hub.input(), IRON.stack(30), false);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(port.status() == BlockStatus.ERROR, "état : " + port.status()))
                .thenWaitUntil(() -> h.assertTrue(inRacks(h, IRON) == 30, "le reste de l'Entrepôt est arrêté"))
                .thenExecute(() -> h.setBlock(PORT.south(), Blocks.AIR))
                .thenSucceed();
    }

    /** Une carte fausse écarte la machine un moment ; « Réessayer » la rend tout de suite. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_blocked_order_can_be_tried_again(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        CouplerBlockEntity c = coupler(h, Blocks.BLAST_FURNACE);
        ServerPlayer p = TestPlayers.join(h, "wa_essai");
        stock(h, 0, DIRT, 10);
        h.startSequence().thenIdle(5)
                .thenExecute(() -> need(h, svc(h).order(p, hub, card("minecraft:blast_furnace", DIRT, DIAMOND), 1).count() == 1, "commande refusée"))
                .thenWaitUntil(() -> h.assertTrue(orders(h).get(0).cause == Cause.NO_OUTPUT && c.failed(orders(h).get(0).id), "cause : " + orders(h).get(0).cause))
                .thenExecute(() -> {
                    c.load(c.saveWithoutMetadata());
                    need(h, c.failed(orders(h).get(0).id), "échec oublié à la sauvegarde");
                    need(h, svc(h).retryOrder(svc(h).net(hub), orders(h).get(0).id) && !c.failed(orders(h).get(0).id), "pas relancée");
                })
                .thenWaitUntil(() -> h.assertTrue(c.ticket() != null, "la machine ne reprend pas la commande"))
                .thenExecute(() -> svc(h).cancelOrder(svc(h).net(hub), orders(h).get(0).id))
                .thenWaitUntil(() -> h.assertTrue(orders(h).isEmpty() && inRacks(h, DIRT) == 10, "la terre revient : " + inRacks(h, DIRT)))
                .thenExecute(() -> TestPlayers.leave(p))
                .thenSucceed();
    }

    /** Une demande déjà en route s'annule, et une livraison bloquée revient d'elle-même aux racks. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 6000)
    public static void warehouse_a_delivery_never_stays_stuck(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        stock(h, 0, IRON, 200);
        ServerPlayer p = TestPlayers.join(h, "wa_bloque");
        h.startSequence().thenIdle(5)
                .thenExecute(() -> need(h, svc(h).ask(p, hub, IRON, 100).count() == 100, "demande refusée"))
                .thenWaitUntil(() -> h.assertTrue(aboard(h) == 100, "chargement"))
                .thenExecute(() -> {
                    Trip t = java.util.stream.Stream.of(WEST, EAST).map(g -> svc(h).porter(WarehouseGameTests.<WarehouseBlockEntity>be(h, g).storeId()).trip).filter(x -> x != null && p.getUUID().equals(x.player)).findFirst().orElseThrow();
                    need(h, !svc(h).cancel(t.id, UUID.randomUUID()) && svc(h).cancel(t.id, p.getUUID()), "annulation refusée");
                })
                .thenWaitUntil(() -> h.assertTrue(inRacks(h, IRON) == 200, "retour après annulation : " + inRacks(h, IRON)))
                .thenExecute(() -> {
                    need(h, svc(h).ask(p, hub, IRON, 50).count() == 50, "seconde demande refusée");
                })
                .thenWaitUntil(() -> h.assertTrue(aboard(h) == 50, "chargement"))
                .thenExecute(() -> {
                    for (int i = 0; i < HubBlockEntity.SLOTS; i++) {
                        hub.output().setStackInSlot(i, new ItemStack(Items.DIRT, 64));
                    }
                })
                .thenWaitUntil(() -> h.assertTrue(inRacks(h, IRON) == 200 && Bins.count(hub.output(), IRON) == 0, "toujours bloqué"))
                .thenExecute(() -> TestPlayers.leave(p))
                .thenSucceed();
    }

    private static long aboard(GameTestHelper h) {
        return java.util.stream.Stream.of(WEST, EAST).mapToLong(g -> svc(h).porter(WarehouseGameTests.<WarehouseBlockEntity>be(h, g).storeId()).cargo.getOrDefault(IRON, 0L)).sum();
    }
}
