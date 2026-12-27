package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.hub.HubBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.porter.Porter;
import fr.eriniumgroup.skyzer.warehouse.rack.CompactorBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.LockerBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackTier;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfBlock;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfItem;
import fr.eriniumgroup.skyzer.warehouse.sort.Families;
import fr.eriniumgroup.skyzer.warehouse.sort.Family;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.EAST;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.MIDDLE;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.WEST;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.be;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.facing;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.inRacks;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.joined;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.lane;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.need;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.out;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.svc;

/** Casier, Rack compacteur, cases réservées et tri (M24, critères 91 à 93). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WarehouseShelfGameTests {

    private static final ItemKey NUGGET = key(new ItemStack(Items.IRON_NUGGET)), INGOT = key(new ItemStack(Items.IRON_INGOT)), BLOCK = key(new ItemStack(Items.IRON_BLOCK)),
            BREAD = key(new ItemStack(Items.BREAD));

    private WarehouseShelfGameTests() {}

    private static ItemKey key(ItemStack s) {
        return ItemKey.of(s);
    }

    private static long carried(GameTestHelper h, ItemKey k) {
        long n = 0;
        for (BlockPos g : new BlockPos[] {WEST, EAST}) {
            Porter p = svc(h).porter(be(h, g).storeId());
            n += p == null ? 0 : p.cargo.getOrDefault(k, 0L);
        }
        return n;
    }

    /** Des lingots déposés ressortent en blocs, et le compte en pépites ne bouge jamais. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 3000)
    public static void warehouse_compactor_gives_any_form(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        ServerPlayer p = TestPlayers.join(h, "wh_compact");
        BlockPos at = new BlockPos(3, 1, 1);
        h.setBlock(at, facing(WarehouseContent.COMPACTOR.get(), Direction.SOUTH));
        CompactorBlockEntity c = be(h, at);
        need(h, c.handInsert(0, key(new ItemStack(Items.SAND)), 4) == 0, "le grès ne redonne pas son sable");
        need(h, c.handInsert(0, INGOT, 1) == 1 && c.storage().forms().size() == 3, "matière : " + c.storage().forms());
        need(h, BLOCK.equals(c.shownKey(0)) && INGOT.equals(c.shownKey(2)) && NUGGET.equals(c.shownKey(3)), "façade");
        need(h, c.handInsert(0, key(new ItemStack(Items.GOLD_INGOT)), 1) == 0, "deuxième matière");
        for (int i = 0; i < 2; i++) {
            need(h, ItemHandlerHelper.insertItem(hub.input(), new ItemStack(Items.IRON_INGOT, 64), false).isEmpty(), "dépôt plein");
        }
        long total = 129 * 9;
        h.onEachTick(() -> {
            long n = 0;
            for (Map.Entry<ItemKey, Integer> e : Map.of(NUGGET, 1, INGOT, 9, BLOCK, 81).entrySet()) {
                n += e.getValue() * (hub.takeable(e.getKey()) + out(hub, e.getKey()) + carried(h, e.getKey()));
            }
            need(h, n + c.storage().units() == total, "compte : " + (n + c.storage().units()) + " pépites au lieu de " + total);
        });
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(c.storage().units() == total, "rangement en cours"))
                .thenExecute(() -> {
                    need(h, svc(h).net(hub).stock().getOrDefault(BLOCK, 0L) == 14 && svc(h).net(hub).stock().getOrDefault(NUGGET, 0L) == total, "stock annoncé");
                    need(h, svc(h).ask(p, hub, BLOCK, 14).count() == 14, "blocs refusés");
                    // 14 blocs promis : il ne reste que 27 pépites
                    need(h, svc(h).ask(p, hub, NUGGET, 1000).count() == 27, "pépites promises deux fois");
                    need(h, svc(h).ask(p, hub, INGOT, 1).count() == 0, "lingot promis deux fois");
                })
                .thenWaitUntil(() -> h.assertTrue(out(hub, BLOCK) == 14 && out(hub, NUGGET) == 27, "livraison en cours"))
                .thenExecute(() -> {
                    need(h, c.toggle(0) != null && c.storage().forms().isEmpty(), "vide, il se libère");
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Une armure va dans le Casier, pas dans un rack ; les kits l'agrandissent ; cassé plein, il garde tout. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 2000)
    public static void warehouse_locker_takes_what_does_not_stack(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        BlockPos at = new BlockPos(8, 2, 1);
        h.setBlock(at, facing(WarehouseContent.LOCKER.get(), Direction.SOUTH));
        LockerBlockEntity l = be(h, at);
        List<ItemKey> worn = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            ItemStack s = new ItemStack(Items.DIAMOND_CHESTPLATE);
            s.setDamageValue(i);
            worn.add(key(s));
            need(h, ItemHandlerHelper.insertItem(hub.input(), s, false).isEmpty(), "dépôt plein");
        }
        need(h, l.handInsert(0, INGOT, 1) == 0, "lingot accepté");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(worn.stream().allMatch(k -> l.shelf().count(k) == 1), "rangement en cours"))
                .thenExecute(() -> {
                    ItemKey sword = key(new ItemStack(Items.IRON_SWORD));
                    need(h, l.room(sword, 100) == 18, "place : " + l.room(sword, 100));
                    BlockPos abs = h.absolutePos(at);
                    ShelfBlock.upgrade(h.getLevel(), abs, h.getBlockState(at), RackTier.COPPER);
                    LockerBlockEntity now = be(h, at);
                    need(h, now == l && l.room(sword, 100) == 45 && l.usedCases() == 9, "palier de cuivre : " + l.room(sword, 100));
                    ItemStack item = l.asItem();
                    need(h, ShelfItem.hasContent(item) && ShelfItem.tier(item) == RackTier.COPPER && item.getMaxStackSize() == 1, "objet emporté");
                }).thenSucceed();
    }

    /** Une case réservée reçoit son objet avant toute autre, et le garde une fois vide. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 2000)
    public static void warehouse_reserved_slot_waits_for_its_item(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        RackBlockEntity far = be(h, new BlockPos(9, 2, 1));
        need(h, far.toggle(2) == null, "case vide sans objet");
        need(h, far.handInsert(2, BREAD, 1) == 1 && far.toggle(2) != null && far.handExtract(2, 64) == 1, "réservation");
        need(h, far.storage().isEmpty() && BREAD.equals(far.shownKey(2)) && far.handKey(2) == null, "elle oublie son objet");
        need(h, far.room(INGOT, 100_000) == 3 * 512, "sa place est donnée à un autre");
        need(h, ItemHandlerHelper.insertItem(hub.input(), new ItemStack(Items.BREAD, 40), false).isEmpty(), "dépôt plein");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(far.storage().count(2) == 40, "rangement en cours : " + inRacks(h, BREAD) + " ailleurs"))
                .thenSucceed();
    }

    /** Critère 93 en petit : deux familles mélangées dans deux couloirs finissent chacune chez elle, puis plus rien ne bouge. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 12000)
    public static void warehouse_sorts_itself_then_rests(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        // une branche au milieu : elle coupe la voie en deux couloirs, et en fait un petit à elle seule
        for (int y = 1; y < 3; y++) {
            h.setBlock(new BlockPos(5, y, 1), net.minecraft.world.level.block.Blocks.AIR);
        }
        h.setBlock(new BlockPos(5, 1, 1), WarehouseContent.RAIL.get());
        for (int pass = 0; pass < 2; pass++) {
            for (int x = 4; x < 7; x++) {
                h.setBlock(new BlockPos(x, 3, 1), joined(h, new BlockPos(x, 3, 1)));
            }
        }
        ItemKey[] mix = {INGOT, BREAD, key(new ItemStack(Items.GOLD_INGOT)), key(new ItemStack(Items.APPLE)), key(new ItemStack(Items.COAL)), key(new ItemStack(Items.CARROT))};
        need(h, Families.of(INGOT) == Family.ORES && Families.of(BREAD) == Family.FOOD && Families.of(mix[4]) == Family.ORES, "familles");
        int k = 0;
        for (int x = 1; x < 10; x++) {
            for (int y = 1; y < 3 && x != 5; y++) {
                RackBlockEntity r = be(h, new BlockPos(x, y, 1));
                need(h, r.handInsert(k % 4, mix[k % 6], 100) == 100, "remplissage");
                k++;
            }
        }
        RackBlockEntity kept = be(h, new BlockPos(9, 1, 1));
        need(h, kept.handInsert(3, key(new ItemStack(Items.COOKIE)), 5) == 5 && kept.toggle(3) != null, "case réservée");
        long[] calm = {0};
        h.onEachTick(() -> {
            WarehouseNet n = svc(h).net(hub);
            if (n == null || n.racks.size() != 16) {
                return;
            }
            long all = 0;
            for (ItemKey i : mix) {
                all += inRacks(h, i) + carried(h, i);
            }
            need(h, all == 1600, "compte : " + all);
            boolean busy = n.garages.stream().anyMatch(g -> svc(h).porter(g.storeId()).trip != null);
            calm[0] = busy ? 0 : calm[0] + 1;
        });
        h.startSequence()
                .thenIdle(20)
                .thenWaitUntil(() -> h.assertTrue(calm[0] > 300, "tri en cours"))
                .thenExecute(() -> {
                    WarehouseNet n = svc(h).net(hub);
                    need(h, new HashSet<>(n.aisles().values()).size() >= 2, "couloirs : " + n.aisles().values());
                    for (ShelfBlockEntity r : n.racks) {
                        Set<Family> in = new HashSet<>();
                        r.shelf().each((i, c) -> {
                            if (!i.equals(key(new ItemStack(Items.COOKIE)))) {
                                in.add(Families.of(i));
                            }
                        });
                        need(h, in.isEmpty() || in.equals(Set.of(r.family())), r.getBlockPos() + " : " + in + " chez " + r.family());
                    }
                    for (ItemKey i : mix) {
                        long holders = n.racks.stream().filter(r -> r.shelf().count(i) > 0).count();
                        need(h, holders == 1, i + " dans " + holders + " racks");
                    }
                    need(h, kept.storage().count(3) == 5, "la case réservée a bougé");
                    SkyzerBeyond.LOGGER.info("[Essais] Entrepôt : trié en {} ticks", h.getTick() - 300);
                }).thenSucceed();
    }
}
