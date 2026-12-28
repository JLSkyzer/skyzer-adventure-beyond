package fr.eriniumgroup.skyzer.gametest;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.contracts.ContractService;
import fr.eriniumgroup.skyzer.contracts.model.Contract;
import fr.eriniumgroup.skyzer.contracts.model.ContractDraft;
import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import fr.eriniumgroup.skyzer.contracts.model.ContractType;
import fr.eriniumgroup.skyzer.contracts.model.Difficulty;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.contracts.model.TargetKind;
import fr.eriniumgroup.skyzer.crew.Crest;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.exchange.ExchangeContent;
import fr.eriniumgroup.skyzer.exchange.stall.StallBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.Rule;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.craft.Card;
import fr.eriniumgroup.skyzer.warehouse.craft.Cards;
import fr.eriniumgroup.skyzer.warehouse.craft.OutputBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.hub.HubBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import fr.eriniumgroup.skyzer.warehouse.net.PorterTracks;
import fr.eriniumgroup.skyzer.warehouse.net.S2CPorters;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.panel.StockFeed;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlock;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.porter.Porter;
import fr.eriniumgroup.skyzer.warehouse.porter.SeatEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.TankBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rail.Cell;
import fr.eriniumgroup.skyzer.warehouse.screen.ScreenBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.trip.Trip;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.EAST;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.WEST;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.be;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.facing;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.inRacks;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.lane;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.need;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.svc;

/** Finitions (M28) : fluides, écran mural, promenade, Contrats, Étal. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WarehouseFinishGameTests {

    private static final ItemKey IRON = ItemKey.of(new ItemStack(Items.IRON_INGOT)), WATER = DropItem.key(new FluidStack(Fluids.WATER, 1));
    private static final BlockPos TANK = new BlockPos(5, 1, 1), STOCK = new BlockPos(1, 1, 1), IN = new BlockPos(7, 1, 3), OUT = new BlockPos(8, 1, 3);

    private WarehouseFinishGameTests() {}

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

    private static IFluidHandler reservoir(GameTestHelper h, BlockPos at) {
        h.setBlock(at, BuiltInRegistries.BLOCK.get(new ResourceLocation("create", "fluid_tank")));
        return h.getLevel().getBlockEntity(h.absolutePos(at)).getCapability(ForgeCapabilities.FLUID_HANDLER).resolve().orElseThrow();
    }

    private static TankBlockEntity tank(GameTestHelper h) {
        h.setBlock(TANK, facing(WarehouseContent.TANK.get(), Direction.SOUTH));
        return be(h, TANK);
    }

    /** Une Cuve déjà pleine de ce fluide. */
    static void cistern(GameTestHelper h, FluidStack fluid) {
        need(h, tank(h).handInsert(0, DropItem.key(fluid), fluid.getAmount()) == fluid.getAmount(), "remplissage de la Cuve");
    }

    private static long carried(GameTestHelper h, ItemKey k) {
        return svc(h).porter(be(h, WEST).storeId()).cargo.getOrDefault(k, 0L) + svc(h).porter(be(h, EAST).storeId()).cargo.getOrDefault(k, 0L);
    }

    /** Un réservoir se vide dans la Cuve, puis un autre se remplit : des Porteurs font la route, au millième de seau près. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_tank_is_filled_and_emptied_by_porters(GameTestHelper h) {
        lane(h);
        TankBlockEntity tank = tank(h);
        IFluidHandler from = reservoir(h, IN.south());
        need(h, from.fill(new FluidStack(Fluids.WATER, 6500), IFluidHandler.FluidAction.EXECUTE) == 6500, "remplissage");
        PortBlockEntity in = place(h, WarehouseContent.IMPORTER.get(), IN);
        IFluidHandler[] to = {null};
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(tank.shelf().count(WATER) == 6500, "dans la Cuve : " + tank.shelf().count(WATER) + ", tampon " + Bins.count(in.buffer(), WATER)))
                .thenExecute(() -> {
                    need(h, from.getFluidInTank(0).isEmpty(), "le réservoir n'est pas vide");
                    h.setBlock(IN, WarehouseContent.CABLE.get());
                    PortBlockEntity out = place(h, WarehouseContent.EXPORTER.get(), OUT);
                    to[0] = reservoir(h, OUT.south());
                    need(h, out.choose(new ItemStack(Items.WATER_BUCKET)), "choix du seau");
                    out.setKeep(1); // un seau
                })
                .thenWaitUntil(() -> h.assertTrue(to[0].getFluidInTank(0).getAmount() == 5500, "livré : " + to[0].getFluidInTank(0).getAmount()))
                .thenExecute(() -> need(h, tank.shelf().count(WATER) == 1000 && carried(h, WATER) == 0, "il doit en rester 1000 : " + tank.shelf().count(WATER)))
                .thenSucceed();
    }

    /** Un Garage démonté avec un fluide à bord, une Cuve et un Importeur relus depuis leur sauvegarde : rien ne manque. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_fluid_survives_a_broken_garage(GameTestHelper h) {
        lane(h);
        TankBlockEntity tank = tank(h);
        h.setBlock(EAST, Blocks.AIR);
        IFluidHandler from = reservoir(h, IN.south());
        from.fill(new FluidStack(Fluids.LAVA, 8000), IFluidHandler.FluidAction.EXECUTE);
        PortBlockEntity in = place(h, WarehouseContent.IMPORTER.get(), IN);
        ItemKey lava = DropItem.key(new FluidStack(Fluids.LAVA, 1));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(aboard(h, lava) > 0, "chargement : " + Bins.count(in.buffer(), lava)))
                .thenExecute(() -> {
                    CompoundTag port = in.saveWithoutMetadata();
                    in.load(port);
                    long there = from.getFluidInTank(0).getAmount() + Bins.count(in.buffer(), lava) + aboard(h, lava) + tank.shelf().count(lava);
                    need(h, there == 8000, "avant : " + there);
                    BlockPos at = h.absolutePos(WEST);
                    h.getLevel().destroyBlock(at, true);
                    ItemStack kept = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3)).stream()
                            .filter(e -> e.getItem().is(WarehouseContent.GARAGE.get().asItem())).findFirst().map(e -> {
                                e.discard();
                                return e.getItem();
                            }).orElse(ItemStack.EMPTY);
                    need(h, kept.hasTag(), "le Garage est tombé sans sa charge");
                    h.setBlock(WEST, facing(WarehouseContent.GARAGE.get(), Direction.EAST));
                    CompoundTag t = be(h, WEST).saveWithoutMetadata();
                    t.merge(kept.getTagElement("BlockEntityTag"));
                    be(h, WEST).load(t);
                })
                .thenWaitUntil(() -> h.assertTrue(tank.shelf().count(lava) == 8000, "dans la Cuve : " + tank.shelf().count(lava)))
                .thenExecute(() -> {
                    tank.load(tank.saveWithoutMetadata());
                    need(h, tank.shelf().count(lava) == 8000 && tank.shownKey(0).equals(lava), "Cuve relue : " + tank.shelf().count(lava));
                }).thenSucceed();
    }

    private static long aboard(GameTestHelper h, ItemKey k) {
        Porter p = svc(h).porter(be(h, WEST).storeId());
        return p == null ? 0 : p.cargo.getOrDefault(k, 0L);
    }

    /** Un fluide n'entre jamais dans un rack ni un Hub, et ne se demande pas au Hub ; un objet n'entre pas dans une Cuve. */
    @GameTest(template = "empty11x3x5")
    public static void warehouse_drops_stay_in_tanks(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        TankBlockEntity tank = tank(h);
        ServerPlayer p = TestPlayers.join(h, "wh_goutte");
        RackBlockEntity rack = be(h, STOCK);
        h.startSequence().thenIdle(5).thenExecute(() -> {
            need(h, svc(h).handInsert(tank, 0, WATER, 3000) == 3000, "Cuve");
            need(h, svc(h).handInsert(tank, 1, IRON, 5) == 0, "objet pris par la Cuve");
            need(h, svc(h).handInsert(rack, 0, WATER, 1000) == 0, "fluide pris par un rack");
            need(h, !ItemHandlerHelper.insertItem(hub.input(), WATER.stack(1), false).isEmpty(), "fluide pris par le Hub");
            need(h, svc(h).ask(p, hub, WATER, 1000).count() == 0, "fluide demandé au Hub");
        }).thenSucceed();
    }

    /** Un joueur verse un seau dans la Cuve, puis le reprend, sans gain ni perte ; un inconnu ne peut ni l'un ni l'autre. */
    @GameTest(template = "empty11x3x5")
    public static void warehouse_bucket_goes_in_and_out(GameTestHelper h) {
        lane(h);
        TankBlockEntity tank = tank(h);
        ServerPlayer p = TestPlayers.join(h, "wh_seau"), other = TestPlayers.join(h, "wh_seau2");
        tank.setOwner(p);
        BlockPos at = h.absolutePos(TANK);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at).add(-.25, .25, .5), Direction.SOUTH, at, false);
        h.startSequence().thenIdle(5).thenExecute(() -> {
            for (ServerPlayer who : List.of(p, other)) {
                who.moveTo(Vec3.atBottomCenterOf(h.absolutePos(TANK.south(2))));
                who.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
                who.gameMode.useItemOn(who, h.getLevel(), who.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            }
            need(h, tank.shelf().count(WATER) == 1000, "versé : " + tank.shelf().count(WATER));
            need(h, p.getMainHandItem().is(Items.BUCKET) && other.getMainHandItem().is(Items.WATER_BUCKET), "en main : " + p.getMainHandItem() + ", " + other.getMainHandItem());
            other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
            other.gameMode.useItemOn(other, h.getLevel(), other.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            need(h, tank.shelf().count(WATER) == 1000 && other.getMainHandItem().is(Items.BUCKET), "un inconnu s'est servi");
            p.gameMode.useItemOn(p, h.getLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            need(h, tank.shelf().count(WATER) == 0 && p.getMainHandItem().is(Items.WATER_BUCKET), "repris : " + tank.shelf().count(WATER) + ", " + p.getMainHandItem());
        }).thenSucceed();
    }

    /** Quinze plaques font un seul écran ; en casser une le redécoupe, et le réglage est gardé. */
    @GameTest(template = "empty11x3x5")
    public static void warehouse_wall_screens_join_and_split(GameTestHelper h) {
        // vu du sud, la droite est vers l'est
        for (int x = 2; x < 7; x++) {
            for (int y = 0; y < 3; y++) {
                h.setBlock(new BlockPos(x, y, 1), facing(WarehouseContent.SCREEN.get(), Direction.SOUTH));
            }
        }
        ScreenBlockEntity whole = ((ScreenBlockEntity) be(h, new BlockPos(6, 2, 1))).whole();
        need(h, whole != null && whole == be(h, new BlockPos(2, 0, 1)) && whole.width() == 5 && whole.height() == 3, "un seul écran 5 × 3");
        whole.next();
        whole.pin(IRON);
        h.setBlock(new BlockPos(4, 1, 1), Blocks.AIR);
        Set<ScreenBlockEntity> left = new HashSet<>();
        int area = 0;
        for (int x = 2; x < 7; x++) {
            for (int y = 0; y < 3; y++) {
                if (h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(x, y, 1))) instanceof ScreenBlockEntity s) {
                    need(h, s.whole() != null, "morceau sans écran");
                    left.add(s.whole());
                }
            }
        }
        for (ScreenBlockEntity s : left) {
            area += s.width() * s.height();
        }
        need(h, area == 14, "surface : " + area);
        need(h, left.stream().anyMatch(s -> s.mode() == ScreenBlockEntity.Mode.ORDERS && s.pins().contains(IRON)), "réglages perdus");
        h.succeed();
    }

    /** Un joueur monte : le Porteur se promène mât baissé, l'autre fait le travail, et la descente ne finit pas dans un bloc. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 2000)
    public static void warehouse_ride_leaves_the_work_to_the_other(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        ServerPlayer p = TestPlayers.join(h, "wh_monte"), other = TestPlayers.join(h, "wh_monte2");
        var id = be(h, WEST).storeId();
        be(h, WEST).setOwner(p);
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 1, 3)));
        Set<Cell> seen = new HashSet<>();
        boolean[] on = {false};
        h.onEachTick(() -> {
            if (on[0]) {
                Porter q = svc(h).porter(id);
                seen.add(q.here(svc(h).now()));
                need(h, q.motion.last().mast() == 0 && q.cargo.isEmpty(), "il travaille avec quelqu'un dessus");
            }
        });
        h.startSequence().thenIdle(5).thenExecute(() -> {
                    other.moveTo(at);
                    svc(h).ride(other, id);
                    need(h, !other.isPassenger(), "un inconnu est monté");
                    p.moveTo(at.add(40, 0, 0));
                    svc(h).ride(p, id);
                    need(h, !p.isPassenger(), "monté de trop loin");
                    p.moveTo(at);
                    svc(h).ride(p, id);
                    need(h, p.getVehicle() instanceof SeatEntity, "pas monté");
                    on[0] = true;
                    need(h, ItemHandlerHelper.insertItem(hub.input(), IRON.stack(64), false).isEmpty(), "dépôt");
                })
                .thenWaitUntil(() -> h.assertTrue(inRacks(h, IRON) == 64 && seen.size() >= 6, "rangés : " + inRacks(h, IRON) + ", cases vues : " + seen.size()))
                .thenExecute(() -> {
                    Vec3 seat = p.getVehicle().position();
                    need(h, p.position().distanceTo(seat) < 1.5, "le joueur ne suit pas");
                    on[0] = false;
                    p.stopRiding();
                    need(h, p.level().noCollision(p), "descendu dans un bloc : " + p.position());
                }).thenIdle(5).thenExecute(() -> need(h, !svc(h).porter(id).ridden(), "le siège reste")).thenSucceed();
    }

    /** Un Contrat est rempli par un Porteur : le compte est exact, et ce qui arrive après la fin reste au Terminal. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 3000)
    public static void warehouse_delivers_a_contract(GameTestHelper h) {
        lane(h);
        OutputBlockEntity out = place(h, WarehouseContent.OUTPUT.get(), IN);
        need(h, WarehouseGameTests.<RackBlockEntity>be(h, STOCK).handInsert(0, IRON, 200) == 200, "remplissage");
        ServerPlayer p = TestPlayers.join(h, "wh_contrat");
        ContractService s = ContractService.get(p.server);
        s.forgetForTest(p.getUUID());
        Contract c = s.addForTest(p, new ContractDraft(SkyzerOrder.ENGRENAGE, ContractPeriod.DAILY, ContractType.DELIVERY, TargetKind.ITEM, "minecraft:iron_ingot", 50, Difficulty.EASY, false, 1), 100);
        Contract late = s.addForTest(p, new ContractDraft(SkyzerOrder.SEVE, ContractPeriod.DAILY, ContractType.DELIVERY, TargetKind.ITEM, "minecraft:iron_ingot", 10, Difficulty.EASY, false, 1), 101);
        var all = svc(h).contracts();
        h.startSequence().thenIdle(5).thenExecute(() -> {
                    need(h, all.offer(p, c) == 50, "offre : " + all.offer(p, c));
                    need(h, all.send(p, c.id).count() == 50, "envoi refusé");
                    need(h, all.offer(p, c) == 0 && all.send(p, c.id).count() == 0, "envoyé deux fois");
                })
                .thenWaitUntil(() -> h.assertTrue(c.completed, "progression : " + c.progress))
                .thenExecute(() -> {
                    need(h, c.progress == 50 && inRacks(h, IRON) == 150 && out.has(IRON, 99) == 0, "compte : " + c.progress + ", " + inRacks(h, IRON) + ", " + out.has(IRON, 99));
                    need(h, all.send(p, late.id).count() == 10, "second envoi refusé");
                    s.credit(p, late.id, 10); // livré autrement pendant la route
                    need(h, late.completed, "second Contrat");
                })
                .thenWaitUntil(() -> h.assertTrue(all.coming(late.id) == 0 && out.has(IRON, 99) == 10, "au Terminal : " + out.has(IRON, 99)))
                .thenIdle(30)
                .thenExecute(() -> {
                    need(h, out.has(IRON, 99) == 10 && inRacks(h, IRON) == 140, "les objets devaient rester au Terminal");
                    s.forgetForTest(p.getUUID());
                }).thenSucceed();
    }

    /** Un Exporteur collé à un Étal remplit le coffre où cet Étal vend. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 3000)
    public static void warehouse_exporter_restocks_a_stall(GameTestHelper h) {
        lane(h);
        ServerPlayer p = TestPlayers.join(h, "wh_etal");
        need(h, WarehouseGameTests.<RackBlockEntity>be(h, STOCK).handInsert(0, IRON, 100) == 100, "remplissage");
        PortBlockEntity port = place(h, WarehouseContent.EXPORTER.get(), OUT);
        port.setOwner(p);
        BlockPos stall = OUT.south(), store = null;
        h.setBlock(stall, ExchangeContent.STALL.get());
        StallBlockEntity be = (StallBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(stall));
        be.setOwner(p);
        for (Direction d : new Direction[] {Direction.UP, Direction.EAST, Direction.WEST}) {
            // l'Étal n'accepte qu'un stockage de son propre chunk
            BlockPos at = stall.relative(d);
            h.setBlock(at, Blocks.CHEST);
            be.link(d);
            if (be.linkedHandler().isPresent()) {
                store = at;
                break;
            }
            h.setBlock(at, Blocks.AIR);
        }
        need(h, store != null, "aucun stockage lié");
        ChestBlockEntity chest = (ChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(store));
        port.choose(IRON.stack(1));
        port.setKeep(40);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(chest.countItem(Items.IRON_INGOT) == 60, "dans l'Étal : " + chest.countItem(Items.IRON_INGOT) + " " + port.state()))
                .thenIdle(40)
                .thenExecute(() -> need(h, chest.countItem(Items.IRON_INGOT) == 60 && inRacks(h, IRON) == 40, "seuil dépassé"))
                .thenSucceed();
    }

    /** S6.3 : le seul Porteur sert la demande d'un joueur avant les ingrédients d'une fabrication, pourtant demandés plus tôt. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_players_come_before_the_workshop(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        h.setBlock(EAST, Blocks.AIR);
        WarehouseCraftGameTests.place(h, WarehouseContent.CRAFT_STATION.get(), new BlockPos(7, 1, 3));
        WarehouseCraftGameTests.place(h, WarehouseContent.OUTPUT.get(), new BlockPos(8, 1, 3));
        ItemKey gold = WarehouseCraftGameTests.key(Items.GOLD_INGOT), gem = WarehouseCraftGameTests.key(Items.DIAMOND);
        WarehouseCraftGameTests.stock(h, 0, IRON, 90);
        WarehouseCraftGameTests.stock(h, 1, gold, 5);
        WarehouseCraftGameTests.stock(h, 2, gem, 5);
        ServerPlayer p = TestPlayers.join(h, "wh_priorite");
        Card<ItemKey> block = Cards.table(h.getLevel(), Collections.nCopies(9, IRON));
        List<String> done = new ArrayList<>();
        h.onEachTick(() -> {
            Porter r = svc(h).porter(be(h, WEST).storeId());
            if (r != null && r.trip != null) {
                String what = r.trip.kind + (r.trip.wanted == null ? "" : " " + r.trip.wanted.token());
                if (done.isEmpty() || !done.get(done.size() - 1).equals(what)) {
                    done.add(what);
                }
            }
        });
        h.startSequence().thenIdle(5)
                .thenExecute(() -> need(h, svc(h).ask(p, hub, gold, 1).count() == 1, "or refusé"))
                .thenWaitUntil(() -> h.assertTrue(!done.isEmpty(), "départ attendu"))
                .thenExecute(() -> need(h, svc(h).order(p, be(h, WarehouseGameTests.MIDDLE), block, 4).count() == 4, "commande refusée"))
                .thenWaitUntil(() -> h.assertTrue(svc(h).trips().stream().anyMatch(t -> t.kind == Trip.Kind.SUPPLY), "ingrédients attendus"))
                .thenExecute(() -> {
                    need(h, done.size() == 1, "le Porteur est déjà reparti : " + done);
                    need(h, svc(h).ask(p, hub, gem, 1).count() == 1, "diamant refusé");
                })
                .thenWaitUntil(() -> h.assertTrue(done.stream().anyMatch(x -> x.startsWith("SUPPLY")), "en cours : " + done))
                .thenExecute(() -> {
                    need(h, done.indexOf("FETCH " + gem.token()) == 1, "ordre : " + done);
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Un très grand stock part en plusieurs envois : l'objet le plus rare finit par arriver, et rien n'est effacé en route. */
    @GameTest(template = "empty11x3x5")
    public static void warehouse_rare_items_reach_the_page(GameTestHelper h) {
        Map<ItemKey, Long> stock = new LinkedHashMap<>();
        for (int i = 0; i < 4000; i++) {
            ItemStack s = new ItemStack(Items.PAPER);
            s.getOrCreateTag().putInt("Essai", i);
            stock.put(ItemKey.of(s), 5000L - i);
        }
        ItemKey rare = ItemKey.of(new ItemStack(Items.NETHER_STAR));
        stock.put(rare, 1L);
        StockFeed feed = new StockFeed();
        Set<String> seen = new HashSet<>();
        int sends = 0;
        for (JsonObject o = feed.diff(stock, Map.of()); o.size() > 0; o = feed.diff(stock, Map.of())) {
            need(h, ++sends <= 50 && o.entrySet().stream().noneMatch(e -> e.getValue().isJsonNull()), "envoi " + sends + " : un objet présent est effacé");
            seen.addAll(o.keySet());
        }
        need(h, seen.size() == stock.size() && seen.contains(rare.token()), "arrivés : " + seen.size() + " sur " + stock.size());
        stock.remove(rare);
        need(h, feed.diff(stock, Map.of()).get(rare.token()).isJsonNull(), "l'objet parti reste affiché");
        h.succeed();
    }

    /** S7.1 : un favori garde sa quantité, se relance d'un clic, et vit à côté du minimum du même objet. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 4000)
    public static void warehouse_favourite_is_made_again(GameTestHelper h) {
        HubBlockEntity hub = lane(h);
        WarehouseCraftGameTests.place(h, WarehouseContent.CRAFT_STATION.get(), new BlockPos(7, 1, 3));
        WarehouseCraftGameTests.place(h, WarehouseContent.OUTPUT.get(), new BlockPos(8, 1, 3));
        WarehouseCraftGameTests.stock(h, 0, IRON, 90);
        ItemKey block = WarehouseCraftGameTests.key(Items.IRON_BLOCK);
        ServerPlayer p = TestPlayers.join(h, "wh_favori");
        h.startSequence().thenIdle(5)
                .thenExecute(() -> {
                    need(h, svc(h).favourite(p, hub, block, 4) && svc(h).rule(p, hub, IRON, 10, false) && svc(h).favourite(p, hub, IRON, 7), "réglages refusés");
                    List<Rule> rules = svc(h).rules(svc(h).net(hub));
                    Rule iron = rules.stream().filter(r -> r.key().equals(IRON)).findFirst().orElseThrow(), kept = rules.stream().filter(r -> r.key().equals(block)).findFirst().orElseThrow();
                    need(h, rules.size() == 2 && iron.min() == 10 && iron.again() == 7 && kept.again() == 4 && kept.min() == 0, "réglages : " + rules);
                    need(h, iron.equals(Rule.load(iron.save())), "relu : " + Rule.load(iron.save()));
                    svc(h).favourite(p, hub, IRON, 0);
                    need(h, svc(h).rules(svc(h).net(hub)).stream().anyMatch(r -> r.key().equals(IRON) && r.min() == 10 && r.again() == 0), "le minimum est parti avec le favori");
                    svc(h).make(p, hub, kept.key(), kept.again());
                })
                .thenWaitUntil(() -> {
                    long n = Bins.count(WarehouseGameTests.<OutputBlockEntity>be(h, new BlockPos(8, 1, 3)).bin(), block);
                    h.assertTrue(n == 4, "blocs au Terminal : " + n);
                })
                .thenExecute(() -> {
                    svc(h).favourite(p, hub, block, 0);
                    need(h, svc(h).rules(svc(h).net(hub)).size() == 1, "un favori enlevé laisse une trace");
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** S6 : le Porteur d'un Équipage porte son sigle et son blason, et les clients les reçoivent. */
    @GameTest(template = "empty11x3x5")
    public static void warehouse_porter_wears_the_crew_crest(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "wh_blason"), alone = TestPlayers.join(h, "wh_seul");
        CrewService crews = CrewService.get(p.server);
        fr.eriniumgroup.skyzer.economy.EconomyService.get(p.server).credit(p.getUUID(), 1_000_000, fr.eriniumgroup.skyzer.economy.TxType.ADMIN, "blason");
        try {
            Crest crest = new Crest("star", "moon", 0x3EE6C4, 0xFEDCBA);
            var founded = crews.found(p, "Liste Blason", "WBLZ", crest);
            need(h, founded.ok(), "Équipage non fondé : " + founded);
            S2CPorters.Livery l = PorterTracks.livery(p.server, p.getUUID());
            need(h, l != null && l.tag().equals("WBLZ") && l.crest().equals(crest), "livrée : " + l);
            need(h, PorterTracks.livery(p.server, alone.getUUID()) == null && PorterTracks.livery(p.server, null) == null, "sans Équipage, la coque reste d'origine");
            Porter robot = new Porter(java.util.UUID.randomUUID(), h.getLevel().dimension(), new Cell(0, 0, 0), 0);
            for (S2CPorters.Livery worn : new S2CPorters.Livery[] {l, null}) {
                var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                S2CPorters.encode(new S2CPorters(7, List.of(new S2CPorters.Track(robot.id, robot.motion, false, ItemStack.EMPTY, ItemStack.EMPTY, List.of(), worn)), List.of(robot.id)), buf);
                S2CPorters read = S2CPorters.decode(buf);
                need(h, java.util.Objects.equals(worn, read.tracks().get(0).livery()) && read.removed().equals(List.of(robot.id)) && !buf.isReadable(), "relu : " + read);
            }
        } finally {
            crews.dissolve(p, "Liste Blason");
            TestPlayers.leave(p);
            TestPlayers.leave(alone);
        }
        h.succeed();
    }
}
