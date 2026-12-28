package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalAxisKineticBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlock;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.craft.Card;
import fr.eriniumgroup.skyzer.warehouse.craft.Cause;
import fr.eriniumgroup.skyzer.warehouse.craft.CouplerBlock;
import fr.eriniumgroup.skyzer.warehouse.craft.CouplerBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.OutputBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.smart.Machines;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import net.createmod.catnip.math.Pointing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static fr.eriniumgroup.skyzer.gametest.WarehouseCraftGameTests.A;
import static fr.eriniumgroup.skyzer.gametest.WarehouseCraftGameTests.OUT;
import static fr.eriniumgroup.skyzer.gametest.WarehouseCraftGameTests.all;
import static fr.eriniumgroup.skyzer.gametest.WarehouseCraftGameTests.card;
import static fr.eriniumgroup.skyzer.gametest.WarehouseCraftGameTests.coupler;
import static fr.eriniumgroup.skyzer.gametest.WarehouseCraftGameTests.ground;
import static fr.eriniumgroup.skyzer.gametest.WarehouseCraftGameTests.key;
import static fr.eriniumgroup.skyzer.gametest.WarehouseCraftGameTests.orders;
import static fr.eriniumgroup.skyzer.gametest.WarehouseCraftGameTests.place;
import static fr.eriniumgroup.skyzer.gametest.WarehouseCraftGameTests.stock;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.MIDDLE;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.be;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.facing;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.lane;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.need;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.svc;

/** Machines de Create (M30, S18) : le joueur demande un objet, l'Entrepôt trouve la recette et sert la vraie machine. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WarehouseCreateGameTests {

    private static final BlockPos M = A.south(), TOOL = M.above(2);

    private WarehouseCreateGameTests() {}

    private static Item create(String id) {
        return BuiltInRegistries.ITEM.get(new ResourceLocation("create", id));
    }

    private static void motor(GameTestHelper h, BlockPos at, Direction to, int speed) {
        h.setBlock(at, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING, to));
        ((CreativeMotorBlockEntity) h.getBlockEntity(at)).generatedSpeed.setValue(speed);
    }

    private static void press(GameTestHelper h, BlockPos at) {
        h.setBlock(at, AllBlocks.MECHANICAL_PRESS.getDefaultState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
    }

    private static CouplerBlockEntity aimed(GameTestHelper h, BlockPos at, Direction to) {
        h.setBlock(at, facing(WarehouseContent.COUPLER.get(), Direction.NORTH).setValue(CouplerBlock.TO, to));
        return be(h, at);
    }

    private static String state(GameTestHelper h) {
        return orders(h).stream().map(o -> o.card.result().key().token() + " " + o.made + "/" + o.wanted() + " " + o.cause).toList().toString();
    }

    /** Demande {@code n} objets et attend que la commande s'efface d'elle-même. */
    private static void ask(GameTestHelper h, String name, CouplerBlockEntity c, String machine, ItemKey goal, int n, OutputBlockEntity out, Consumer<ServerPlayer> after) {
        ServerPlayer p = TestPlayers.join(h, name);
        List<WarehouseService.Asked> said = new ArrayList<>();
        long[] t = new long[2];
        h.startSequence().thenIdle(30)
                .thenExecute(() -> {
                    need(h, c.machineId().equals(machine), "machine : " + c.machineId());
                    t[0] = h.getTick();
                    h.onEachTick(() -> t[1] = t[1] == 0 && c.saveWithoutMetadata().getLong("Loaded") > 0 ? h.getTick() : t[1]);
                    svc(h).make(p, be(h, MIDDLE), goal, n).thenAccept(said::add);
                })
                .thenWaitUntil(() -> h.assertTrue(!said.isEmpty(), "calcul en cours"))
                .thenExecute(() -> need(h, said.get(0).count() == n, "refus : " + said.get(0).message().getString()))
                .thenWaitUntil(() -> h.assertTrue(orders(h).isEmpty(), "en cours : " + state(h) + " " + c.cause() + " " + c.ticket()))
                .thenExecute(() -> {
                    need(h, Bins.count(out.bin(), goal) >= n, "au Terminal : " + Bins.count(out.bin(), goal));
                    need(h, ground(h, goal) == 0, "au sol : " + ground(h, goal));
                    org.apache.logging.log4j.LogManager.getLogger("skyzer-essais").info("[rythme] {} : chargé en {} ticks, fini en {}, un tour en {}", name, t[1] - t[0], h.getTick() - t[0], Math.round(c.pace()));
                    after.accept(p);
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    @GameTest(template = "empty11x3x5", timeoutTicks = 6000)
    public static void warehouse_create_millstone(GameTestHelper h) {
        lane(h);
        CouplerBlockEntity c = coupler(h, AllBlocks.MILLSTONE.get());
        motor(h, M.below(), Direction.UP, 256);
        stock(h, 0, key(Items.GRAVEL), 40);
        ask(h, "wc_meule", c, "create:millstone", key(Items.FLINT), 12, place(h, WarehouseContent.OUTPUT.get(), OUT), p -> need(h, all(h, key(Items.GRAVEL)) == 28, "gravier : " + all(h, key(Items.GRAVEL))));
    }

    @GameTest(template = "empty11x3x5", timeoutTicks = 6000)
    public static void warehouse_create_press_on_depot(GameTestHelper h) {
        lane(h);
        CouplerBlockEntity c = coupler(h, AllBlocks.DEPOT.get());
        press(h, TOOL);
        motor(h, TOOL.east(), Direction.WEST, 256);
        stock(h, 0, key(Items.IRON_INGOT), 40);
        ask(h, "wc_presse", c, "create:depot|create:mechanical_press", key(create("iron_sheet")), 12, place(h, WarehouseContent.OUTPUT.get(), OUT),
                p -> need(h, all(h, key(Items.IRON_INGOT)) == 28, "fer : " + all(h, key(Items.IRON_INGOT))));
    }

    /** La même presse, au-dessus d'un bassin, compacte trois ingrédients. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 8000)
    public static void warehouse_create_press_on_basin(GameTestHelper h) {
        lane(h);
        CouplerBlockEntity c = coupler(h, AllBlocks.BASIN.get());
        press(h, TOOL);
        motor(h, TOOL.east(), Direction.WEST, 256);
        stock(h, 0, key(Items.EGG), 16);
        stock(h, 1, key(Items.SUGAR), 20);
        stock(h, 2, key(create("cinder_flour")), 20);
        ask(h, "wc_compactage", c, "create:basin|create:mechanical_press", key(create("blaze_cake_base")), 6, place(h, WarehouseContent.OUTPUT.get(), OUT),
                p -> need(h, all(h, key(Items.EGG)) == 10 && all(h, key(Items.SUGAR)) == 14 && all(h, key(create("cinder_flour"))) == 14, "reste : " + all(h, key(Items.EGG)) + ", " + all(h, key(Items.SUGAR)) + ", " + all(h, key(create("cinder_flour")))));
    }

    /** Du laiton demande un brûleur : l'Entrepôt l'allume au charbon, puis mélange. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 8000)
    public static void warehouse_create_heated_mixer(GameTestHelper h) {
        lane(h);
        CouplerBlockEntity c = coupler(h, AllBlocks.BASIN.get());
        h.setBlock(M.below(), AllBlocks.BLAZE_BURNER.getDefaultState().setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.SMOULDERING));
        h.setBlock(TOOL, AllBlocks.MECHANICAL_MIXER.getDefaultState());
        h.setBlock(TOOL.east(), AllBlocks.COGWHEEL.getDefaultState());
        motor(h, TOOL.east().below(), Direction.UP, 256);
        stock(h, 0, key(Items.COPPER_INGOT), 20);
        stock(h, 1, key(create("zinc_ingot")), 20);
        stock(h, 2, key(Items.COAL), 64);
        ask(h, "wc_laiton", c, "create:basin|create:mechanical_mixer", key(create("brass_ingot")), 12, place(h, WarehouseContent.OUTPUT.get(), OUT), p -> {
            need(h, all(h, key(Items.COPPER_INGOT)) == 14 && all(h, key(create("zinc_ingot"))) == 14, "métal : " + all(h, key(Items.COPPER_INGOT)) + ", " + all(h, key(create("zinc_ingot"))));
            need(h, all(h, key(Items.COAL)) < 64, "le brûleur n'a rien reçu");
        });
    }

    /** Deux ingrédients : l'un sur le dépôt, l'autre dans la main du déployeur. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 8000)
    public static void warehouse_create_deployer(GameTestHelper h) {
        lane(h);
        CouplerBlockEntity c = coupler(h, AllBlocks.DEPOT.get());
        h.setBlock(TOOL, AllBlocks.DEPLOYER.getDefaultState().setValue(BlockStateProperties.FACING, Direction.DOWN).setValue(DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE, true));
        motor(h, TOOL.east(), Direction.WEST, 256);
        stock(h, 0, key(create("shaft")), 20);
        stock(h, 1, key(Items.OAK_PLANKS), 20);
        ask(h, "wc_deployeur", c, "create:depot|create:deployer", key(create("cogwheel")), 6, place(h, WarehouseContent.OUTPUT.get(), OUT),
                p -> need(h, all(h, key(create("shaft"))) == 14 && all(h, key(Items.OAK_PLANKS)) == 14, "reste : " + all(h, key(create("shaft"))) + ", " + all(h, key(Items.OAK_PLANKS))));
    }

    /** Lavage : le vent traverse l'eau. Une chance sur quatre : l'Entrepôt recommence jusqu'à avoir le compte. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 12000)
    public static void warehouse_create_washing_tries_again(GameTestHelper h) {
        lane(h);
        CouplerBlockEntity c = coupler(h, AllBlocks.DEPOT.get());
        fan(h);
        stock(h, 0, key(Items.GRAVEL), 200);
        ask(h, "wc_lavage", c, "create:depot|create:encased_fan|splashing", key(Items.FLINT), 6, place(h, WarehouseContent.OUTPUT.get(), OUT), p -> {
            long used = 200 - all(h, key(Items.GRAVEL));
            org.apache.logging.log4j.LogManager.getLogger("skyzer-essais").info("[hasard] {} graviers pour 6 silex", used);
            need(h, used >= 6 && used < 120, "graviers lavés : " + used);
        });
    }

    /** Hantise : le même vent, à travers un feu des âmes. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 8000)
    public static void warehouse_create_haunting(GameTestHelper h) {
        lane(h);
        CouplerBlockEntity c = coupler(h, AllBlocks.DEPOT.get());
        h.setBlock(M.east(), Blocks.SOUL_CAMPFIRE);
        h.setBlock(M.east(2), AllBlocks.ENCASED_FAN.getDefaultState().setValue(BlockStateProperties.FACING, Direction.WEST));
        motor(h, M.east(3), Direction.WEST, 256);
        stock(h, 0, key(Items.INK_SAC), 20);
        ask(h, "wc_hantise", c, "create:depot|create:encased_fan|haunting", key(Items.GLOW_INK_SAC), 6, place(h, WarehouseContent.OUTPUT.get(), OUT),
                p -> need(h, all(h, key(Items.INK_SAC)) == 14, "encre : " + all(h, key(Items.INK_SAC))));
    }

    private static void fan(GameTestHelper h) {
        h.setBlock(M.east().south(), Blocks.GLASS); // l'eau du panneau coulerait
        h.setBlock(M.east(), Blocks.OAK_SIGN.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
        h.setBlock(M.east(2), AllBlocks.ENCASED_FAN.getDefaultState().setValue(BlockStateProperties.FACING, Direction.WEST));
        motor(h, M.east(3), Direction.WEST, 256);
    }

    /** Une carte au hasard qui ne donne jamais rien finit par le dire, au lieu d'user tout le stock. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 12000)
    public static void warehouse_create_hopeless_card_gives_up(GameTestHelper h) {
        lane(h);
        CouplerBlockEntity c = coupler(h, AllBlocks.DEPOT.get());
        fan(h);
        stock(h, 0, key(Items.GRAVEL), 200);
        ServerPlayer p = TestPlayers.join(h, "wc_malchance");
        Card<ItemKey> plain = card("create:depot|create:encased_fan|splashing", key(Items.GRAVEL), key(Items.DIAMOND));
        h.startSequence().thenIdle(30)
                .thenExecute(() -> need(h, svc(h).order(p, be(h, MIDDLE), new Card<>(plain.machine(), plain.inputs(), plain.outputs(), .5), 20).count() == 20, "commande refusée"))
                .thenWaitUntil(() -> h.assertTrue(orders(h).get(0).cause == Cause.NO_OUTPUT, "en cours : " + state(h) + " " + c.ticket()))
                .thenExecute(() -> {
                    need(h, all(h, key(Items.GRAVEL)) >= 130, "graviers usés : " + (200 - all(h, key(Items.GRAVEL))));
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Roues de broyage : l'entrée au-dessus, la sortie contre le dépôt où tombe le résultat. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 8000)
    public static void warehouse_create_crushing_line(GameTestHelper h) {
        lane(h);
        place(h, WarehouseContent.COUPLER.get(), A);
        CouplerBlockEntity c = aimed(h, A.above(), Direction.SOUTH), exit = aimed(h, A, Direction.SOUTH);
        BlockPos mill = M.above();
        h.setBlock(M, AllBlocks.DEPOT.get());
        BlockState wheel = AllBlocks.CRUSHING_WHEEL.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z);
        h.setBlock(mill.west(), wheel);
        h.setBlock(mill.east(), wheel);
        motor(h, mill.west().south(), Direction.NORTH, 128);
        motor(h, mill.east().south(), Direction.NORTH, -128);
        c.link(CouplerBlockEntity.Mode.ENTRY, 3, "");
        exit.link(CouplerBlockEntity.Mode.EXIT, 3, "");
        h.runAfterDelay(10, () -> {
            BlockState s = h.getBlockState(mill);
            need(h, AllBlocks.CRUSHING_WHEEL_CONTROLLER.has(s), "pas de contrôleur : " + s);
            if (s.getValue(BlockStateProperties.FACING) != Direction.DOWN) { // les roues tournent à l'envers
                motor(h, mill.west().south(), Direction.NORTH, -128);
                motor(h, mill.east().south(), Direction.NORTH, 128);
            }
        });
        stock(h, 0, key(Items.RAW_IRON), 40);
        ask(h, "wc_broyage", c, "create:crushing_wheel_controller", key(create("crushed_raw_iron")), 12, place(h, WarehouseContent.OUTPUT.get(), OUT), p -> {
            need(h, h.getBlockState(mill).getValue(CrushingWheelControllerBlock.VALID), "contrôleur invalide");
            need(h, all(h, key(Items.RAW_IRON)) == 28, "minerai : " + all(h, key(Items.RAW_IRON)));
        });
    }

    /** La scie pousse ses planches d'un côté ou de l'autre : une sortie de chaque côté. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 8000)
    public static void warehouse_create_saw_with_two_exits(GameTestHelper h) {
        OutputBlockEntity out = saw(h);
        stock(h, 0, key(Items.OAK_LOG), 52);
        CouplerBlockEntity c = be(h, A);
        java.util.Map<java.util.UUID, Long> rounds = rounds(h, key(Items.STRIPPED_OAK_LOG));
        int[] idle = new int[3];
        h.onEachTick(() -> { // occupée, elle dit ne rien accepter : le Coupleur ne doit pas la croire pour longtemps
            long in = c.saveWithoutMetadata().getLong("Loaded");
            idle[2] = in > 0 ? 1 : idle[2];
            boolean waits = idle[2] > 0 && c.ticket() != null && c.ticket().runs() > in && ((com.simibubi.create.content.kinetics.saw.SawBlockEntity) h.getBlockEntity(M)).inventory.isEmpty();
            idle[0] = waits ? idle[0] + 1 : 0;
            idle[1] = Math.max(idle[1], idle[0]);
        });
        ask(h, "wc_scie", c, "create:mechanical_saw", key(Items.STRIPPED_OAK_LOG), 48, out, p -> {
            need(h, all(h, key(Items.OAK_LOG)) == 4, "bûches : " + all(h, key(Items.OAK_LOG)));
            need(h, idle[1] < 40, "la scie attend " + idle[1] + " ticks");
            // ce qu'un robot vient déjà chercher ne fait pas partir le suivant pour une seule bûche
            need(h, rounds.values().stream().allMatch(n -> n >= 8), "bûches par tournée : " + rounds.values());
        });
    }

    /** La scie sait faire cinq choses d'un même alliage et les enchaîne : l'Entrepôt règle son filtre, puis le rend vide. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 8000)
    public static void warehouse_create_saw_cuts_only_what_is_asked(GameTestHelper h) {
        OutputBlockEntity out = saw(h);
        stock(h, 0, key(create("andesite_alloy")), 20);
        ask(h, "wc_scie_choix", be(h, A), "create:mechanical_saw", key(create("shaft")), 36, out, p -> {
            need(h, all(h, key(create("andesite_alloy"))) == 14, "alliage : " + all(h, key(create("andesite_alloy"))));
            need(h, filter(h).getFilter().isEmpty(), "filtre laissé : " + filter(h).getFilter());
        });
    }

    /** Un filtre posé par un joueur est son choix : l'Entrepôt n'y touche pas, et ne demande pas à cette scie ce qu'il refuse. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 400)
    public static void warehouse_create_saw_keeps_the_players_filter(GameTestHelper h) {
        saw(h);
        CouplerBlockEntity c = be(h, A);
        var card = new fr.eriniumgroup.skyzer.warehouse.craft.Card<>("create:mechanical_saw", List.of(new fr.eriniumgroup.skyzer.warehouse.craft.Card.Part<>(key(create("andesite_alloy")), 1)),
                List.of(new fr.eriniumgroup.skyzer.warehouse.craft.Card.Part<>(key(create("shaft")), 6)));
        h.startSequence().thenIdle(30)
                .thenExecute(() -> {
                    need(h, c.suits(card), "refuse sans filtre");
                    filter(h).setFilter(new net.minecraft.world.item.ItemStack(create("andesite_ladder")));
                    need(h, !c.suits(card), "accepte malgré le filtre");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    need(h, filter(h).getFilter().is(create("andesite_ladder")), "filtre changé : " + filter(h).getFilter());
                    filter(h).setFilter(new net.minecraft.world.item.ItemStack(create("shaft")));
                    need(h, c.suits(card), "refuse avec le bon filtre");
                })
                .thenSucceed();
    }

    private static com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour filter(GameTestHelper h) {
        return com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour.get(h.getLevel(), h.absolutePos(M), com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour.TYPE);
    }

    /** Une scie qui tourne, un dépôt et un Coupleur de sortie de chaque côté. */
    private static OutputBlockEntity saw(GameTestHelper h) {
        lane(h);
        BlockPos end = new BlockPos(9, 1, 3);
        OutputBlockEntity out = place(h, WarehouseContent.OUTPUT.get(), end);
        CouplerBlockEntity c = aimed(h, A, Direction.SOUTH);
        h.setBlock(M, AllBlocks.MECHANICAL_SAW.getDefaultState().setValue(BlockStateProperties.FACING, Direction.UP).setValue(DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE, false));
        motor(h, M.south(), Direction.NORTH, 128);
        c.link(CouplerBlockEntity.Mode.ENTRY, 1, "");
        for (BlockPos p : List.of(A.west(), A.east())) {
            h.setBlock(p.south(), AllBlocks.DEPOT.get());
            aimed(h, p, Direction.SOUTH).link(CouplerBlockEntity.Mode.EXIT, 1, "");
        }
        return out;
    }

    /** Bec verseur : la bouteille dessous, le fluide dedans. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 8000)
    public static void warehouse_create_spout_takes_the_fluid(GameTestHelper h) {
        lane(h);
        CouplerBlockEntity c = coupler(h, AllBlocks.DEPOT.get());
        h.setBlock(TOOL, AllBlocks.SPOUT.get());
        WarehouseFinishGameTests.cistern(h, new FluidStack(Fluids.LAVA, 8000));
        stock(h, 0, key(create("blaze_cake_base")), 20);
        ask(h, "wc_bec", c, "create:depot|create:spout", key(create("blaze_cake")), 6, place(h, WarehouseContent.OUTPUT.get(), OUT),
                p -> need(h, all(h, key(create("blaze_cake_base"))) == 14, "bases : " + all(h, key(create("blaze_cake_base")))));
    }

    /** Ce que chaque tournée est venue prendre aux machines, dans l'ordre des départs. */
    private static java.util.Map<java.util.UUID, Long> rounds(GameTestHelper h, ItemKey key) {
        java.util.Map<java.util.UUID, Long> rounds = new java.util.LinkedHashMap<>();
        java.util.Set<java.util.UUID> works = new java.util.HashSet<>();
        h.onEachTick(() -> {
            if (works.isEmpty() && svc(h).net(be(h, MIDDLE)) != null) {
                svc(h).net(be(h, MIDDLE)).works.forEach(w -> works.add(w.storeId()));
            }
            svc(h).trips().stream().filter(t -> t.kind == fr.eriniumgroup.skyzer.warehouse.trip.Trip.Kind.HARVEST && !rounds.containsKey(t.id)).forEach(t -> t.stops.stream()
                    .filter(s -> s.take() && works.contains(s.store()) && s.key().equals(key)).forEach(s -> rounds.put(t.id, s.count())));
        });
        return rounds;
    }

    /** Vidangeur : la bouteille au Terminal, le miel dans la Cuve. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 8000)
    public static void warehouse_create_drain_keeps_the_fluid(GameTestHelper h) {
        lane(h);
        CouplerBlockEntity c = coupler(h, AllBlocks.ITEM_DRAIN.get());
        FluidStack honey = new FluidStack(BuiltInRegistries.FLUID.get(new ResourceLocation("create", "honey")), 1000);
        WarehouseFinishGameTests.cistern(h, honey);
        stock(h, 0, key(Items.HONEY_BOTTLE), 20);
        java.util.Map<java.util.UUID, Long> rounds = rounds(h, key(Items.GLASS_BOTTLE));
        ask(h, "wc_vidangeur", c, "create:item_drain", key(Items.GLASS_BOTTLE), 12, place(h, WarehouseContent.OUTPUT.get(), OUT), p -> {
            // un quart de seau n'est pas 250 objets : le robot attend un vrai lot
            need(h, rounds.values().iterator().next() >= 3, "bouteilles par tournée : " + rounds.values());
            need(h, all(h, key(Items.HONEY_BOTTLE)) == 8, "bouteilles : " + all(h, key(Items.HONEY_BOTTLE)));
            long n = all(h, DropItem.key(honey));
            need(h, n == 4000, "miel : " + n);
        });
    }

    /** Assembleurs mécaniques : chaque objet dans sa case, le résultat poussé dans le Coupleur. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 10000)
    public static void warehouse_create_mechanical_crafters(GameTestHelper h) {
        lane(h);
        OutputBlockEntity out = place(h, WarehouseContent.OUTPUT.get(), A.west());
        CouplerBlockEntity c = aimed(h, A, Direction.EAST);
        for (int i = 0; i < 5; i++) {
            for (int y = 0; y < 2; y++) {
                h.setBlock(A.east(1 + i).above(y), crafter(y > 0 ? Direction.DOWN : Direction.WEST));
            }
        }
        h.setBlock(A.east().above(2), AllBlocks.COGWHEEL.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        motor(h, A.east().above(2).south(), Direction.NORTH, 256);
        stock(h, 0, key(create("andesite_alloy")), 5);
        stock(h, 1, key(create("precision_mechanism")), 5);
        stock(h, 2, key(create("fluid_pipe")), 10);
        stock(h, 3, key(Items.COPPER_INGOT), 10);
        ask(h, "wc_assembleurs", c, "create:mechanical_crafter", key(create("potato_cannon")), 2, out, p -> need(h, all(h, key(create("fluid_pipe"))) == 4 && all(h, key(Items.COPPER_INGOT)) == 6 && all(h, key(create("precision_mechanism"))) == 3,
                "reste : " + all(h, key(create("fluid_pipe"))) + " tuyaux, " + all(h, key(Items.COPPER_INGOT)) + " cuivre"));
    }

    private static BlockState crafter(Direction to) {
        BlockState s = AllBlocks.MECHANICAL_CRAFTER.getDefaultState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        for (Pointing p : Pointing.values()) {
            if (MechanicalCrafterBlock.getTargetDirection(s.setValue(MechanicalCrafterBlock.POINTING, p)) == to) {
                return s.setValue(MechanicalCrafterBlock.POINTING, p);
            }
        }
        throw new IllegalArgumentException(to.toString());
    }

    /** Une chaîne d'assemblage sur tapis : bec, presse, presse. L'entrée pose, la sortie reprend au bout. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 10000)
    public static void warehouse_create_assembly_line(GameTestHelper h) {
        lane(h);
        BlockPos in = A.west(), belt = in.south(), tool = belt.above(2); // quatre blocs : tout tient devant les rails
        OutputBlockEntity out = place(h, WarehouseContent.OUTPUT.get(), OUT);
        h.setBlock(A, WarehouseContent.CABLE.get());
        CouplerBlockEntity c = aimed(h, in, Direction.SOUTH), exit = aimed(h, in.east(3), Direction.SOUTH);
        for (BlockPos end : List.of(belt, belt.east(3))) {
            h.setBlock(end, AllBlocks.SHAFT.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        }
        BeltConnectorItem.createBelts(h.getLevel(), h.absolutePos(belt), h.absolutePos(belt.east(3)));
        motor(h, belt.south(), Direction.NORTH, 64);
        h.setBlock(tool.east(), AllBlocks.SPOUT.get());
        press(h, tool.east(2));
        press(h, tool.east(3));
        motor(h, tool.east(4), Direction.WEST, 256);
        c.link(CouplerBlockEntity.Mode.ENTRY, 5, "create:sequenced_assembly");
        exit.link(CouplerBlockEntity.Mode.EXIT, 5, "");
        h.runAfterDelay(10, () -> {
            need(h, h.getBlockEntity(belt) instanceof BeltBlockEntity, "pas de tapis");
            if (((BeltBlockEntity) h.getBlockEntity(belt)).getMovementFacing() != Direction.EAST) {
                motor(h, belt.south(), Direction.NORTH, -64);
            }
        });
        h.onEachTick(() -> h.getBlockEntity(tool.east()).getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.UP).ifPresent(f -> f.fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE)));
        stock(h, 0, key(create("powdered_obsidian")), 20);
        ask(h, "wc_chaine", c, "create:sequenced_assembly", key(create("sturdy_sheet")), 6, out,
                p -> need(h, all(h, key(create("powdered_obsidian"))) == 14, "poudre : " + all(h, key(create("powdered_obsidian")))));
    }

    /** Une carte dessinée à la main apprend du carnet de recettes ses chances et le feu qu'il lui faut. */
    @GameTest(template = "empty11x3x5", timeoutTicks = 1200)
    public static void warehouse_create_card_learns_the_recipe(GameTestHelper h) {
        Card<ItemKey> wash = card("create:depot|create:encased_fan|splashing", key(Items.GRAVEL), key(Items.FLINT)),
                brass = new Card<>("create:basin|create:mechanical_mixer", List.of(new Card.Part<>(key(Items.COPPER_INGOT), 1), new Card.Part<>(key(create("zinc_ingot")), 1)), List.of(new Card.Part<>(key(create("brass_ingot")), 1)));
        h.succeedWhen(() -> {
            h.assertTrue(!svc(h).plans().ways(key(Items.FLINT)).isEmpty(), "recettes en lecture");
            Card<ItemKey> w = svc(h).plans().known(wash), b = svc(h).plans().known(brass);
            need(h, w.random() && Math.abs(w.odds() - .25) < 1e-6, "chances : " + w.odds());
            need(h, b.machine().equals(brass.machine() + Machines.HEATED) && b.result().count() == 2, "laiton : " + b);
        });
    }
}
