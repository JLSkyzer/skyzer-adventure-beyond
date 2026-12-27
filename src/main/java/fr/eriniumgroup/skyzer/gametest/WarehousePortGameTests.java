package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.vigie.VigieBlockEntity;
import fr.eriniumgroup.skyzer.vigie.VigieContent;
import fr.eriniumgroup.skyzer.vigie.logic.Combinator;
import fr.eriniumgroup.skyzer.vigie.logic.Comparison;
import fr.eriniumgroup.skyzer.vigie.logic.Condition;
import fr.eriniumgroup.skyzer.vigie.logic.OutputMode;
import fr.eriniumgroup.skyzer.vigie.logic.VigieSettings;
import fr.eriniumgroup.skyzer.vigie.logic.WatchedItem;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.hub.HubBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.journal.Op;
import fr.eriniumgroup.skyzer.warehouse.journal.OpId;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlock;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.port.PortMenu;
import fr.eriniumgroup.skyzer.warehouse.port.PortMode;
import fr.eriniumgroup.skyzer.warehouse.port.PortState;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.EAST;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.WEST;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.be;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.facing;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.inRacks;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.lane;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.need;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.svc;

/** Importeur et Exporteur (M24, S7.4). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WarehousePortGameTests {

    private static final ItemKey IRON = ItemKey.of(new ItemStack(Items.IRON_INGOT)), DIRT = ItemKey.of(new ItemStack(Items.DIRT));
    private static final BlockPos IN = new BlockPos(7, 1, 3), OUT = new BlockPos(8, 1, 3);

    private WarehousePortGameTests() {}

    /** Un port devant la voie, relié par le Hub du milieu ou son voisin, et un coffre dans son dos. */
    private static PortBlockEntity port(GameTestHelper h, Block b, BlockPos at) {
        for (int x = 6; x <= at.getX(); x++) {
            if (h.getBlockState(new BlockPos(x, 1, 3)).isAir()) {
                h.setBlock(new BlockPos(x, 1, 3), WarehouseContent.CABLE.get());
            }
        }
        h.setBlock(at, facing(b, Direction.NORTH).setValue(PortBlock.TO, Direction.SOUTH));
        return be(h, at);
    }

    private static ChestBlockEntity chest(GameTestHelper h, BlockPos port) {
        BlockPos at = port.south();
        if (!h.getBlockState(at).is(Blocks.CHEST)) {
            h.setBlock(at, Blocks.CHEST);
        }
        return (ChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
    }

    private static long in(ChestBlockEntity c, ItemKey k) {
        long n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) {
            n += k.matches(c.getItem(i)) ? c.getItem(i).getCount() : 0;
        }
        return n;
    }

    private static long carried(GameTestHelper h, ItemKey k) {
        return svc(h).porter(be(h, WEST).storeId()).cargo.getOrDefault(k, 0L) + svc(h).porter(be(h, EAST).storeId()).cargo.getOrDefault(k, 0L);
    }

    /** Un coffre se vide dans les racks : seulement les objets choisis, et le compte ne bouge jamais. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 3000)
    public static void warehouse_importer_empties_a_chest(GameTestHelper h) {
        lane(h);
        PortBlockEntity port = port(h, WarehouseContent.IMPORTER.get(), IN);
        ChestBlockEntity chest = chest(h, IN);
        for (int i = 0; i < 6; i++) {
            chest.setItem(i * 3, new ItemStack(Items.IRON_INGOT, 50));
        }
        chest.setItem(1, new ItemStack(Items.DIRT, 64));
        ItemStack full = new ItemStack(WarehouseContent.rack(fr.eriniumgroup.skyzer.warehouse.rack.RackTier.BASE));
        need(h, port.choose(new ItemStack(Items.IRON_INGOT, 12)) && !port.choose(new ItemStack(Items.IRON_INGOT)), "choix");
        need(h, port.filter().getStackInSlot(0).getCount() == 1, "le choix n'est qu'une image");
        need(h, port.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).resolve().orElseThrow().insertItem(0, full, true).getCount() == 1, "objet hors du choix accepté d'un tuyau");
        h.onEachTick(() -> {
            long n = in(chest, IRON) + Bins.count(port.buffer(), IRON) + carried(h, IRON) + inRacks(h, IRON);
            need(h, svc(h).net(port) == null || n == 300, "compte : " + n);
        });
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(inRacks(h, IRON) == 300, "rangement en cours : " + inRacks(h, IRON)))
                .thenExecute(() -> need(h, in(chest, DIRT) == 64 && port.state() == PortState.OK, "la terre n'était pas choisie"))
                .thenSucceed();
    }

    /** L'Exporteur remplit un coffre sans passer sous le seuil, s'arrête au signal, et rend ce qui n'est plus choisi. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_exporter_keeps_the_threshold(GameTestHelper h) {
        lane(h);
        PortBlockEntity port = port(h, WarehouseContent.EXPORTER.get(), OUT);
        ChestBlockEntity chest = chest(h, OUT);
        RackBlockEntity far = be(h, new BlockPos(1, 1, 1));
        need(h, far.handInsert(0, IRON, 400) == 400, "remplissage");
        need(h, port.choose(new ItemStack(Items.IRON_INGOT)), "choix");
        port.setKeep(150);
        port.setMode(PortMode.WITH_SIGNAL);
        h.onEachTick(() -> {
            long n = in(chest, IRON) + Bins.count(port.buffer(), IRON) + carried(h, IRON) + inRacks(h, IRON);
            need(h, svc(h).net(port) == null || n == 400 && inRacks(h, IRON) >= port.keep(), "compte : " + n + ", gardé : " + inRacks(h, IRON));
        });
        h.startSequence()
                .thenIdle(100)
                .thenExecute(() -> {
                    need(h, inRacks(h, IRON) == 400 && port.state() == PortState.PAUSED, "il travaille sans signal : " + port.state());
                    h.setBlock(OUT.above(), Blocks.REDSTONE_BLOCK);
                })
                .thenWaitUntil(() -> h.assertTrue(in(chest, IRON) == 250, "export en cours : " + in(chest, IRON)))
                .thenIdle(60)
                .thenExecute(() -> {
                    need(h, inRacks(h, IRON) == 150, "seuil franchi");
                    // coffre plein : il garde une pile d'avance, et la rend quand son choix change
                    for (int i = 0; i < 27; i++) {
                        if (chest.getItem(i).isEmpty() || chest.getItem(i).getCount() < 64) {
                            chest.setItem(i, chest.getItem(i).isEmpty() ? new ItemStack(Items.DIRT, 64) : chest.getItem(i));
                        }
                    }
                    port.setKeep(0);
                })
                .thenWaitUntil(() -> h.assertTrue(port.state() == PortState.BLOCKED, "coffre pas encore plein : " + port.state()))
                .thenExecute(() -> port.filter().setStackInSlot(0, new ItemStack(Items.GOLD_INGOT)))
                .thenWaitUntil(() -> h.assertTrue(Bins.count(port.buffer(), IRON) == 0 && carried(h, IRON) == 0, "retour en cours"))
                .thenSucceed();
    }

    /** Critère 94 : la Vigie lit le stock de l'Entrepôt et commande l'Exporteur ; le surplus part, le stock s'arrête au seuil. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_vigie_commands_the_exporter(GameTestHelper h) {
        lane(h);
        PortBlockEntity port = port(h, WarehouseContent.EXPORTER.get(), OUT);
        ChestBlockEntity chest = chest(h, OUT);
        h.setBlock(OUT.above(), VigieContent.STOCK_WATCHER.get());
        VigieBlockEntity vigie = (VigieBlockEntity) h.getBlockEntity(OUT.above());
        WatchedItem iron = new WatchedItem(new ResourceLocation("iron_ingot"), Optional.empty(), false);
        vigie.applySettings(new VigieSettings(List.of(new Condition(iron, Comparison.GT, 150)), Combinator.AND, OutputMode.BINARY, Optional.empty(), 0, 1000, 20));
        RackBlockEntity far = be(h, new BlockPos(1, 1, 1));
        need(h, far.handInsert(0, IRON, 120) == 120 && port.choose(new ItemStack(Items.IRON_INGOT)), "remplissage");
        port.setKeep(150);
        port.setMode(PortMode.WITH_SIGNAL);
        h.startSequence()
                .thenIdle(80)
                .thenExecute(() -> {
                    need(h, vigie.online() && vigie.signal() == 0 && vigie.displayCounts()[0] == 120 && port.state() == PortState.PAUSED, "sous le seuil : " + vigie.signal() + ", " + port.state());
                    need(h, far.handInsert(0, IRON, 200) == 200, "arrivage");
                })
                .thenWaitUntil(() -> h.assertTrue(vigie.signal() == 15, "la Vigie ne voit pas le surplus"))
                .thenWaitUntil(() -> h.assertTrue(in(chest, IRON) == 170, "surplus en route : " + in(chest, IRON)))
                .thenWaitUntil(() -> h.assertTrue(vigie.signal() == 0, "signal resté allumé"))
                .thenIdle(80)
                .thenExecute(() -> need(h, inRacks(h, IRON) == 150 && in(chest, IRON) == 170 && port.state() == PortState.PAUSED, "stock " + inRacks(h, IRON)))
                .thenSucceed();
    }

    /** Façade : le câble caché relie toujours, ce qui n'est pas un bloc plein est refusé, et la casse rend les deux. */
    @GameTest(template = "empty3x3x3", timeoutTicks = 60)
    public static void warehouse_facade_hides_the_cable_and_gives_all_back(GameTestHelper h) {
        BlockPos hub = new BlockPos(0, 1, 1), at = new BlockPos(1, 1, 1), panel = new BlockPos(2, 1, 1);
        h.setBlock(hub, facing(WarehouseContent.HUB.get(), Direction.WEST));
        h.setBlock(panel, facing(WarehouseContent.PANEL.get(), Direction.EAST));
        h.setBlock(at, WarehouseContent.CABLE.get());
        ServerPlayer p = TestPlayers.join(h, "wh_facade");
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.getInventory().clearContent();
        for (var bad : List.of(Items.GLASS, Items.CHEST, Items.OAK_SLAB, Items.TORCH, Items.BREAD)) {
            click(h, p, at, new ItemStack(bad, 2));
            need(h, h.getBlockState(at).is(WarehouseContent.CABLE.get()) && p.getMainHandItem().getCount() == 2, bad + " accepté en façade");
        }
        click(h, p, at, new ItemStack(Items.OAK_LOG, 2));
        need(h, h.getBlockState(at).is(WarehouseContent.FACADE.get()) && p.getMainHandItem().getCount() == 1, "façade refusée");
        var be = (fr.eriniumgroup.skyzer.warehouse.net.FacadeBlockEntity) h.getBlockEntity(at);
        need(h, be.look().is(Blocks.OAK_LOG), "aspect " + be.look());
        be.load(be.saveWithFullMetadata());
        need(h, be.look() != null && be.look().is(Blocks.OAK_LOG), "aspect perdu au rechargement");
        h.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    need(h, svc(h).net(be(h, hub)) != null && svc(h).net(be(h, hub)) == svc(h).net(be(h, panel)), "la façade coupe les données");
                    p.getInventory().clearContent();
                    p.setShiftKeyDown(true);
                    click(h, p, at, ItemStack.EMPTY);
                    need(h, h.getBlockState(at).is(WarehouseContent.CABLE.get()) && p.getInventory().countItem(Items.OAK_LOG) == 1, "façade retirée");
                    p.setShiftKeyDown(false);
                    click(h, p, at, new ItemStack(Items.STONE));
                    var drops = Block.getDrops(h.getBlockState(at), h.getLevel(), h.absolutePos(at), h.getBlockEntity(at));
                    need(h, drops.size() == 2 && drops.stream().anyMatch(s -> s.is(Items.STONE)) && drops.stream().anyMatch(s -> s.is(WarehouseContent.CABLE_ITEM.get())), "rendu : " + drops);
                    TestPlayers.leave(p);
                })
                .thenSucceed();
    }

    private static void click(GameTestHelper h, ServerPlayer p, BlockPos at, ItemStack held) {
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, held);
        BlockPos abs = h.absolutePos(at);
        h.getBlockState(at).use(h.getLevel(), p, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(abs), Direction.UP, abs, false));
    }

    /** Importeur et Exporteur sur le même coffre : l'objet repris n'y retourne pas sans fin. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 1500)
    public static void warehouse_ports_never_loop(GameTestHelper h) {
        lane(h);
        PortBlockEntity in = port(h, WarehouseContent.IMPORTER.get(), IN), out = port(h, WarehouseContent.EXPORTER.get(), OUT);
        h.setBlock(IN.south(), Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, Direction.SOUTH)
                .setValue(net.minecraft.world.level.block.ChestBlock.TYPE, net.minecraft.world.level.block.state.properties.ChestType.RIGHT));
        h.setBlock(OUT.south(), Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, Direction.SOUTH)
                .setValue(net.minecraft.world.level.block.ChestBlock.TYPE, net.minecraft.world.level.block.state.properties.ChestType.LEFT));
        RackBlockEntity far = be(h, new BlockPos(1, 1, 1));
        need(h, far.handInsert(0, IRON, 100) == 100 && out.choose(new ItemStack(Items.IRON_INGOT)), "remplissage");
        h.startSequence()
                .thenIdle(300)
                .thenExecute(() -> {
                    need(h, out.state() == PortState.LOOP && inRacks(h, IRON) == 100, "boucle : " + out.state());
                    need(h, in.choose(new ItemStack(Items.DIRT)), "choix");
                })
                .thenWaitUntil(() -> h.assertTrue(in(chest(h, IN), IRON) + in(chest(h, OUT), IRON) == 100, "export en cours"))
                .thenSucceed();
    }

    /** Un entonnoir pousse dans l'Importeur, rien n'en sort par un tuyau ; le choix se fait sans perdre un objet. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 1500)
    public static void warehouse_port_menu_moves_no_item(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        PortBlockEntity port = port(h, WarehouseContent.IMPORTER.get(), IN);
        ServerPlayer p = TestPlayers.join(h, "wh_port");
        need(h, port.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).resolve().orElseThrow().extractItem(0, 64, true).isEmpty(), "un tuyau vide l'Importeur");
        PortMenu m = new PortMenu(1, p.getInventory(), h.absolutePos(IN), port);
        p.getInventory().clearContent();
        p.getInventory().setItem(9, new ItemStack(Items.IRON_INGOT, 30));
        m.setCarried(new ItemStack(Items.GOLD_INGOT, 20));
        for (ClickType t : ClickType.values()) {
            m.clicked(0, 0, t, p);
        }
        m.clicked(1, 0, ClickType.PICKUP, p);
        need(h, m.getCarried().getCount() == 20 && port.filter().getStackInSlot(1).is(Items.GOLD_INGOT) && port.filter().getStackInSlot(1).getCount() == 1, "or");
        m.quickMoveStack(p, 18);
        need(h, p.getInventory().getItem(9).getCount() == 30 && port.chosen().contains(IRON) && Bins.content(port.buffer()).isEmpty(), "fer");
        m.clicked(1, 0, ClickType.PICKUP, p);
        m.setCarried(ItemStack.EMPTY);
        m.clicked(1, 0, ClickType.PICKUP, p);
        need(h, port.chosen().equals(java.util.Set.of(IRON)) && m.getCarried().isEmpty(), "case vidée : " + port.chosen());
        TestPlayers.leave(p);
        h.setBlock(IN.above(), Blocks.HOPPER);
        HopperBlockEntity hopper = (HopperBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(IN.above()));
        hopper.setItem(0, new ItemStack(Items.IRON_INGOT, 5));
        hopper.setItem(1, new ItemStack(Items.DIRT, 5));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(inRacks(h, IRON) == 5, "entonnoir en cours"))
                .thenExecute(() -> need(h, hopper.getItem(1).getCount() == 5 && inRacks(h, DIRT) == 0 && port.state() == PortState.NO_INVENTORY, "terre acceptée"))
                .thenSucceed();
    }

    /** Après une coupure, ce qui existe en double s'efface : l'Exporteur ne pousse pas ce lot, l'Importeur retire le sien. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_ports_repay_after_a_crash(GameTestHelper h) {
        lane(h);
        ItemKey gold = ItemKey.of(new ItemStack(Items.GOLD_INGOT));
        PortBlockEntity in = port(h, WarehouseContent.IMPORTER.get(), IN), out = port(h, WarehouseContent.EXPORTER.get(), OUT);
        ChestBlockEntity from = chest(h, IN), to = chest(h, OUT);
        // le coffre a reçu 64 lingots par un mouvement que le registre n'a jamais connu : les racks les ont encore
        to.setItem(0, new ItemStack(Items.IRON_INGOT, 64));
        need(h, WarehouseGameTests.<RackBlockEntity>be(h, new BlockPos(1, 1, 1)).handInsert(0, IRON, 200) == 200, "remplissage");
        out.log().add(new Op<>(new OpId(77, 5), out.storeId(), IRON, 64));
        svc(h).loaded(out);
        need(h, out.owed(IRON) == 64 && out.log().ids().isEmpty(), "dette de l'Exporteur : " + out.owed(IRON));
        // le coffre a encore 30 lingots qu'un robot a déjà emportés
        from.setItem(0, new ItemStack(Items.GOLD_INGOT, 50));
        in.owe(gold, 30);
        in.load(in.saveWithFullMetadata());
        need(h, in.owed(gold) == 30, "dette perdue au rechargement");
        need(h, in.choose(new ItemStack(Items.GOLD_INGOT)) && out.choose(new ItemStack(Items.IRON_INGOT)), "choix");
        h.onEachTick(() -> {
            long n = in(to, IRON) + Bins.count(out.buffer(), IRON) + carried(h, IRON) + inRacks(h, IRON) - out.owed(IRON);
            need(h, svc(h).net(out) == null || n == 200, "fer : " + n);
        });
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(in(to, IRON) == 200 && inRacks(h, gold) == 20, "fer " + in(to, IRON) + ", or " + inRacks(h, gold)))
                .thenIdle(40)
                .thenExecute(() -> need(h, in(to, IRON) == 200 && in(from, gold) == 0 && inRacks(h, gold) == 20 && in.owed(gold) == 0, "compte final"))
                .thenSucceed();
    }

    /** Une reprise rend 100 lingots à un Importeur déjà plein : il les garde à part, et tout finit dans les racks. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 3000)
    public static void warehouse_full_importer_keeps_what_a_crash_gives_back(GameTestHelper h) {
        lane(h);
        PortBlockEntity in = port(h, WarehouseContent.IMPORTER.get(), IN);
        chest(h, IN);
        for (int i = 0; i < PortBlockEntity.SLOTS; i++) {
            in.buffer().setStackInSlot(i, new ItemStack(Items.IRON_INGOT, 64));
        }
        in.log().add(new Op<>(new OpId(77, 5), in.storeId(), IRON, -100));
        svc(h).loaded(in);
        need(h, in.kept().getOrDefault(IRON, 0L) == 100 && in.log().ids().isEmpty(), "gardé à part : " + in.kept());
        in.load(in.saveWithFullMetadata());
        need(h, in.kept().getOrDefault(IRON, 0L) == 100, "perdu au rechargement");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(inRacks(h, IRON) == 676, "rangé : " + inRacks(h, IRON)))
                .thenExecute(() -> need(h, in.kept().isEmpty() && Bins.count(in.buffer(), IRON) == 0, "reste à l'Importeur"))
                .thenSucceed();
    }

    /** Le joueur a emporté 64 lingots livrés au Hub, et la coupure les a rendus aux racks : un robot les y reprend. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 2000)
    public static void warehouse_hub_repays_after_a_crash(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        RackBlockEntity rack = WarehouseGameTests.be(h, new BlockPos(1, 1, 1));
        need(h, rack.handInsert(0, IRON, 200) == 200, "remplissage");
        // il en avait remis 10 au dépôt : ceux-là paient tout de suite
        hub.input().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 10));
        hub.log().add(new Op<>(new OpId(77, 5), hub.storeId(), IRON, 64));
        svc(h).loaded(hub);
        need(h, hub.owed(IRON) == 54 && Bins.count(hub.input(), IRON) == 0, "dette du Hub : " + hub.owed(IRON));
        hub.load(hub.saveWithFullMetadata());
        need(h, hub.owed(IRON) == 54, "dette perdue au rechargement");
        h.onEachTick(() -> {
            long n = Bins.count(hub.output(), IRON) + carried(h, IRON) + inRacks(h, IRON) - hub.owed(IRON);
            need(h, svc(h).net(hub) == null || n == 146, "fer : " + n);
        });
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(hub.owed(IRON) == 0, "dette : " + hub.owed(IRON)))
                .thenIdle(40)
                .thenExecute(() -> need(h, inRacks(h, IRON) == 146 && Bins.count(hub.output(), IRON) == 0, "compte final : " + inRacks(h, IRON)))
                .thenSucceed();
    }

    /** La voie est coupée pendant une livraison : personne n'attend ce lot, le robot le rapporte dans les racks. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 2000)
    public static void warehouse_unreachable_export_comes_back(GameTestHelper h) {
        lane(h);
        PortBlockEntity port = port(h, WarehouseContent.EXPORTER.get(), OUT);
        ChestBlockEntity chest = chest(h, OUT);
        need(h, WarehouseGameTests.<RackBlockEntity>be(h, new BlockPos(1, 1, 1)).handInsert(0, IRON, 100) == 100 && port.choose(new ItemStack(Items.IRON_INGOT)), "remplissage");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(carried(h, IRON) > 0, "départ attendu"))
                .thenExecute(() -> h.setBlock(new BlockPos(8, 1, 2), Blocks.AIR))
                .thenWaitUntil(() -> h.assertTrue(carried(h, IRON) == 0 && inRacks(h, IRON) == 100, "retour en cours"))
                .thenExecute(() -> need(h, in(chest, IRON) == 0, "livré quand même"))
                .thenSucceed();
    }

    /** Lingots et blocs choisis ensemble : le compacteur ne promet pas deux fois la même matière, et le seuil tient. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 3000)
    public static void warehouse_compactor_never_promises_twice(GameTestHelper h) {
        lane(h);
        ItemKey block = ItemKey.of(new ItemStack(Items.IRON_BLOCK));
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at, facing(WarehouseContent.COMPACTOR.get(), Direction.SOUTH));
        fr.eriniumgroup.skyzer.warehouse.rack.ShelfBlockEntity compactor = be(h, at);
        need(h, compactor.handInsert(compactor.whole(1), block, 10) == 10 && compactor.whole(1) == 0 && compactor.canTake(compactor.whole(1)), "la grande case se prend des deux côtés");
        PortBlockEntity port = port(h, WarehouseContent.EXPORTER.get(), OUT);
        ChestBlockEntity chest = chest(h, OUT);
        need(h, port.choose(new ItemStack(Items.IRON_INGOT)) && port.choose(new ItemStack(Items.IRON_BLOCK)), "choix");
        port.setKeep(2);
        h.onEachTick(() -> {
            long units = 9 * (in(chest, block) + Bins.count(port.buffer(), block) + carried(h, block)) + in(chest, IRON) + Bins.count(port.buffer(), IRON) + carried(h, IRON);
            need(h, compactor.shelf().count(IRON) >= 2 && units + compactor.shelf().count(IRON) == 90, "sortis " + units + ", restent " + compactor.shelf().count(IRON));
        });
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(in(chest, IRON) + 9 * in(chest, block) >= 60, "export en cours"))
                .thenIdle(200)
                .thenSucceed();
    }

    /** Un Casier plein d'objets à données reste assez léger pour voyager, et dit toujours ce qu'il contient. */
    @GameTest(template = "empty3x3x3", timeoutTicks = 20)
    public static void warehouse_heavy_locker_travels_light(GameTestHelper h) {
        var items = new net.minecraft.nbt.ListTag();
        for (int i = 0; i < 300; i++) {
            ItemStack book = new ItemStack(Items.PAPER);
            book.setHoverName(net.minecraft.network.chat.Component.literal("Page " + i));
            book.getOrCreateTag().putString("Text", "x".repeat(4000));
            items.add(ItemKey.of(book).save(1));
        }
        ItemStack full = new ItemStack(WarehouseContent.LOCKER.get());
        full.getOrCreateTag().put("BlockEntityTag", new net.minecraft.nbt.CompoundTag());
        full.getTagElement("BlockEntityTag").put("Items", items);
        var sent = full.getItem().getShareTag(full);
        var first = sent.getCompound("BlockEntityTag").getList("Items", net.minecraft.nbt.Tag.TAG_COMPOUND);
        need(h, sent.sizeInBytes() < 16_000 && ItemKey.load(first.getCompound(0)).stack(1).getHoverName().getString().equals("Page 0"), "envoyé : " + sent.sizeInBytes());
        need(h, full.getTagElement("BlockEntityTag").getList("Items", net.minecraft.nbt.Tag.TAG_COMPOUND).size() == 300, "le vrai contenu a changé");
        h.succeed();
    }
}
