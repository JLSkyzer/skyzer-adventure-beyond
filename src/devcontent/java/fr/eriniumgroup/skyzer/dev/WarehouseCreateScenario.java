package fr.eriniumgroup.skyzer.dev;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalAxisKineticBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.craft.CouplerBlock;
import fr.eriniumgroup.skyzer.warehouse.craft.CouplerBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.OutputBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import fr.eriniumgroup.skyzer.warehouse.rack.TankBlockEntity;
import net.createmod.catnip.math.Pointing;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.apache.logging.log4j.LogManager;

import java.util.List;
import java.util.Map;

import static fr.eriniumgroup.skyzer.dev.FilmActions.page;
import static fr.eriniumgroup.skyzer.dev.FilmKit.faire;
import static fr.eriniumgroup.skyzer.dev.FilmKit.souple;

/** L'Entrepôt, étape 9 (M30) : toutes les machines de Create, une chaîne d'assemblage, une recette au hasard. */
final class WarehouseCreateScenario extends WarehouseCraftScenario {

    private static final int ROW = WORK + 1, BACK = WORK - 1;
    private static final BlockPos LINE_IN = new BlockPos(5, 0, BACK), LINE_OUT = new BlockPos(10, 0, BACK), GRID = new BlockPos(12, 0, BACK), CRUSH_OUT = new BlockPos(19, 0, BACK), CRUSH_IN = CRUSH_OUT.above();
    private static final BlockPos LAVA = new BlockPos(12, 0, RACKS - 1), HONEY = new BlockPos(13, 0, RACKS - 1), WASH = new BlockPos(16, 0, ROW);
    private static final String[] STOCK = {"minecraft:gravel", "minecraft:iron_ingot", "minecraft:raw_iron", "minecraft:copper_ingot", "create:zinc_ingot", "minecraft:coal", "minecraft:red_sand", "create:powdered_obsidian",
            "create:andesite_alloy", "create:precision_mechanism", "create:fluid_pipe", "minecraft:oak_log", "minecraft:stripped_spruce_log", "minecraft:oak_planks", "create:blaze_cake_base", "minecraft:honey_bottle"};
    /** Première tournée, puis la seconde, une fois les machines du premier rang changées. */
    private static final Map<String, Integer> FIRST_ROUND = Map.of("minecraft:flint", 12, "create:iron_sheet", 12, "create:brass_ingot", 12, "create:sturdy_sheet", 6, "create:crushed_raw_iron", 12, "create:potato_cannon", 2),
            SECOND_ROUND = Map.of("minecraft:stripped_oak_log", 32, "create:andesite_casing", 12, "create:blaze_cake", 6, "minecraft:glass_bottle", 6);
    private static final String LUCKY = "minecraft:gold_nugget";

    private volatile boolean yes;

    /** Seulement les machines du second rang : pour les régler sans retourner tout le film. */
    private final boolean end;

    WarehouseCreateScenario(String name) {
        super(name);
        end = name.endsWith("-fin");
    }

    @Override
    String[] goods() {
        return STOCK;
    }

    // --- décor ---

    private void motor(ServerLevel l, int x, int y, int z, Direction to, int speed) {
        set(l, x, y, z, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING, to));
        ((CreativeMotorBlockEntity) l.getBlockEntity(at(x, y, z))).generatedSpeed.setValue(speed);
    }

    private void coupler(ServerLevel l, BlockPos p, Direction front, Direction to) {
        set(l, p.getX(), p.getY(), p.getZ(), facing(WarehouseContent.COUPLER.get(), front).setValue(CouplerBlock.TO, to));
    }

    private void link(ServerLevel l, BlockPos p, CouplerBlockEntity.Mode mode, int color, String does) {
        this.<CouplerBlockEntity>tile(l, p).link(mode, color, does);
    }

    private void press(ServerLevel l, int x, int z) {
        set(l, x, 2, z, AllBlocks.MECHANICAL_PRESS.getDefaultState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
    }

    private void bare(ServerLevel l) {
        for (int x = 9; x <= 19; x++) {
            for (int y = 3; y >= -1; y--) {
                for (int z = ROW; z <= ROW + 2; z++) {
                    if (x != OUT || z != ROW) {
                        set(l, x, y, z, (y < 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.AIR).defaultBlockState());
                    }
                }
            }
        }
    }

    private void factory(ServerLevel l, ServerPlayer p) {
        bare(l);
        int m = ROW + 1;
        for (int x : MELT) {
            coupler(l, new BlockPos(x, 0, ROW), Direction.NORTH, Direction.SOUTH);
        }
        // meule
        motor(l, 10, -1, m, Direction.UP, 256);
        set(l, 10, 0, m, AllBlocks.MILLSTONE.getDefaultState());
        // presse
        set(l, 12, 0, m, AllBlocks.DEPOT.getDefaultState());
        press(l, 12, m);
        motor(l, 13, 2, m, Direction.WEST, 128);
        // mélangeur sur brûleur
        set(l, 14, -1, m, AllBlocks.BLAZE_BURNER.getDefaultState().setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.SMOULDERING));
        set(l, 14, 0, m, AllBlocks.BASIN.getDefaultState());
        set(l, 14, 2, m, AllBlocks.MECHANICAL_MIXER.getDefaultState());
        set(l, 15, 2, m, AllBlocks.COGWHEEL.getDefaultState());
        motor(l, 15, 1, m, Direction.UP, 128);
        // lavage
        set(l, 16, 0, m, AllBlocks.DEPOT.getDefaultState());
        set(l, 17, 0, ROW, Blocks.GLASS.defaultBlockState());
        set(l, 17, 0, m + 1, Blocks.GLASS.defaultBlockState());
        set(l, 18, 0, m, AllBlocks.ENCASED_FAN.getDefaultState().setValue(BlockStateProperties.FACING, Direction.WEST));
        motor(l, 19, 0, m, Direction.WEST, 128);
        set(l, 17, 0, m, Blocks.OAK_SIGN.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
        line(l);
        crushers(l);
        crafters(l);
        for (BlockPos t : List.of(LAVA, HONEY)) {
            put(l, t, facing(WarehouseContent.TANK.get(), Direction.SOUTH));
        }
        FluidStack lava = new FluidStack(Fluids.LAVA, 16_000);
        this.<TankBlockEntity>tile(l, LAVA).handInsert(0, DropItem.key(lava), lava.getAmount());
        MinecraftForge.EVENT_BUS.addListener(this::feed);
        settle(l, p);
    }

    /** Un tapis : bec verseur, deux presses, un dépôt au bout. */
    private void line(ServerLevel l) {
        int z = BACK - 1, from = LINE_IN.getX(), end = LINE_OUT.getX();
        coupler(l, LINE_IN, Direction.SOUTH, Direction.NORTH);
        coupler(l, LINE_OUT, Direction.SOUTH, Direction.NORTH);
        BlockState shaft = AllBlocks.SHAFT.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z);
        set(l, from, 0, z, shaft);
        set(l, end - 1, 0, z, shaft);
        BeltConnectorItem.createBelts(l, at(from, 0, z), at(end - 1, 0, z));
        set(l, end, 0, z, AllBlocks.DEPOT.getDefaultState());
        motor(l, from, 0, z - 1, Direction.SOUTH, 48);
        set(l, from + 1, 2, z, AllBlocks.SPOUT.getDefaultState());
        press(l, from + 2, z);
        press(l, from + 3, z);
        motor(l, from + 4, 2, z, Direction.WEST, 128);
        link(l, LINE_IN, CouplerBlockEntity.Mode.ENTRY, 5, "create:sequenced_assembly");
        link(l, LINE_OUT, CouplerBlockEntity.Mode.EXIT, 5, "");
    }

    private void crushers(ServerLevel l) {
        int x = CRUSH_OUT.getX(), z = BACK - 1;
        coupler(l, CRUSH_OUT, Direction.SOUTH, Direction.NORTH);
        coupler(l, CRUSH_IN, Direction.SOUTH, Direction.NORTH);
        set(l, x, 0, z, AllBlocks.DEPOT.getDefaultState());
        BlockState wheel = AllBlocks.CRUSHING_WHEEL.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z);
        set(l, x - 1, 1, z, wheel);
        set(l, x + 1, 1, z, wheel);
        motor(l, x - 1, 1, z - 1, Direction.SOUTH, 96);
        motor(l, x + 1, 1, z - 1, Direction.SOUTH, -96);
        link(l, CRUSH_IN, CouplerBlockEntity.Mode.ENTRY, 3, "");
        link(l, CRUSH_OUT, CouplerBlockEntity.Mode.EXIT, 3, "");
    }

    private void crafters(ServerLevel l) {
        int x = GRID.getX(), z = GRID.getZ();
        coupler(l, GRID, Direction.SOUTH, Direction.EAST);
        for (int i = 1; i <= 5; i++) {
            set(l, x + i, 0, z, crafter(Direction.WEST));
            set(l, x + i, 1, z, crafter(Direction.DOWN));
        }
        set(l, x + 1, 2, z, AllBlocks.COGWHEEL.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        motor(l, x + 1, 2, z - 1, Direction.SOUTH, 128);
    }

    private static BlockState crafter(Direction to) {
        BlockState s = AllBlocks.MECHANICAL_CRAFTER.getDefaultState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        for (Pointing p : Pointing.values()) {
            if (MechanicalCrafterBlock.getTargetDirection(s.setValue(MechanicalCrafterBlock.POINTING, p)) == to) {
                return s.setValue(MechanicalCrafterBlock.POINTING, p);
            }
        }
        throw new IllegalStateException(to.toString());
    }

    /** Les moteurs tournent dans un sens ou dans l'autre : les roues doivent pousser vers le bas, le tapis vers la sortie. */
    private void turn(ServerLevel l) {
        int x = CRUSH_OUT.getX(), z = BACK - 1;
        BlockState c = l.getBlockState(at(x, 1, z));
        if (!AllBlocks.CRUSHING_WHEEL_CONTROLLER.has(c)) {
            throw new IllegalStateException("roues de broyage : " + c);
        }
        if (c.getValue(BlockStateProperties.FACING) != Direction.DOWN) {
            motor(l, x - 1, 1, z - 1, Direction.SOUTH, -96);
            motor(l, x + 1, 1, z - 1, Direction.SOUTH, 96);
        }
        if (l.getBlockEntity(at(LINE_IN.getX(), 0, z)) instanceof BeltBlockEntity belt && belt.getMovementFacing() != Direction.EAST) {
            motor(l, LINE_IN.getX(), 0, z - 1, Direction.SOUTH, -48);
        }
    }

    /** La scie, le déployeur, le vidangeur et le bec verseur, à la place du premier rang. */
    private void second(ServerLevel l, ServerPlayer p) {
        bare(l);
        int m = ROW + 1;
        set(l, 10, 0, m, AllBlocks.MECHANICAL_SAW.getDefaultState().setValue(BlockStateProperties.FACING, Direction.UP).setValue(DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE, false));
        motor(l, 10, 0, m + 1, Direction.NORTH, 128);
        coupler(l, new BlockPos(10, 0, ROW), Direction.NORTH, Direction.SOUTH);
        for (int x : new int[] {9, 11}) {
            set(l, x, 0, m, AllBlocks.DEPOT.getDefaultState());
            coupler(l, new BlockPos(x, 0, ROW), Direction.NORTH, Direction.SOUTH);
            link(l, new BlockPos(x, 0, ROW), CouplerBlockEntity.Mode.EXIT, 1, "");
        }
        link(l, new BlockPos(10, 0, ROW), CouplerBlockEntity.Mode.ENTRY, 1, "");
        set(l, 13, 0, m, AllBlocks.DEPOT.getDefaultState());
        set(l, 13, 2, m, AllBlocks.DEPLOYER.getDefaultState().setValue(BlockStateProperties.FACING, Direction.DOWN).setValue(DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE, true));
        motor(l, 14, 2, m, Direction.WEST, 128);
        coupler(l, new BlockPos(13, 0, ROW), Direction.NORTH, Direction.SOUTH);
        set(l, 15, 0, m, AllBlocks.ITEM_DRAIN.getDefaultState());
        coupler(l, new BlockPos(15, 0, ROW), Direction.NORTH, Direction.SOUTH);
        set(l, 17, 0, m, AllBlocks.DEPOT.getDefaultState());
        set(l, 17, 2, m, AllBlocks.SPOUT.getDefaultState());
        coupler(l, new BlockPos(17, 0, ROW), Direction.NORTH, Direction.SOUTH);
        settle(l, p);
    }

    private void settle(ServerLevel l, ServerPlayer p) {
        for (BlockPos q : BlockPos.betweenClosed(at(0, 0, 0), at(EAST + 2, 3, 11))) {
            var st = l.getBlockState(q);
            if (st.is(WarehouseContent.CABLE.get()) || st.is(WarehouseContent.RAIL.get())) {
                l.setBlock(q, Block.updateFromNeighbourShapes(st, l, q), Block.UPDATE_ALL);
            }
            if (l.getBlockEntity(q) instanceof WarehouseBlockEntity be && be.owner() == null) {
                be.setOwner(p);
            }
        }
    }

    /** Le bec de la chaîne se sert tout seul en lave : un joueur y mettrait un Exporteur. */
    private void feed(TickEvent.LevelTickEvent e) {
        BlockPos spout = at(LINE_IN.getX() + 1, 2, BACK - 1);
        if (e.phase == TickEvent.Phase.START && e.level instanceof ServerLevel l && l.dimension() == ServerLevel.OVERWORLD && l.isLoaded(spout) && l.getBlockEntity(spout) != null) {
            l.getBlockEntity(spout).getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.UP).ifPresent(h -> h.fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE));
        }
    }

    // --- histoire ---

    /** Demande cet objet, puis attend que la machine l'ait pris en main. Une demande à la fois : l'Entrepôt ne calcule qu'un chemin par joueur. */
    private void ask(List<FilmStep> s, Map<String, Integer> round, String id, BlockPos coupler) {
        int n = round.get(id);
        faire(s, "Demander " + id, mc -> server(mc, (l, p) -> WarehouseService.get(p.server).make(p, tile(l, PANEL), key(id), n)
                .thenAccept(a -> LogManager.getLogger("skyzer-film").info("[film] {} × {} : {}", n, id, a.message().getString()))), 500);
        works(s, "Au travail : " + id, coupler);
    }

    /** Attend que les ingrédients soient dans la machine. La réponse d'avant est oubliée : le serveur répond une image plus tard. */
    private void works(List<FilmStep> s, String name, BlockPos coupler) {
        faire(s, name + ", avant", mc -> server(mc, (l, p) -> yes = false), 300);
        for (int i = 0; i < 4; i++) {
            until(s, name + (i == 0 ? "" : " (" + (i + 1) + ")"), 20, false, mc -> busy(mc, coupler));
            state(s, mc -> busy(mc, coupler));
        }
    }

    private boolean done(Minecraft mc, Map<String, Integer> what) {
        server(mc, (l, p) -> {
            OutputBlockEntity out = tile(l, new BlockPos(OUT, 0, ROW));
            yes = what.entrySet().stream().allMatch(e -> Bins.count(out.bin(), key(e.getKey())) >= e.getValue());
        });
        return yes;
    }

    /** Une longue attente en plusieurs étapes : l'automate coupe toute étape à 90 s. Dit ce que fait chaque Porteur entre deux. */
    private void patience(List<FilmStep> s, String what, int times, java.util.function.Predicate<Minecraft> done) {
        for (int i = 1; i <= times; i++) {
            faire(s, "Oublier", mc -> server(mc, (l, p) -> yes = false), 300);
            until(s, what + (i == 1 ? "" : " (" + i + ")"), 80, i == times, done);
            state(s, done);
        }
    }

    /** Si rien n'est fini : ce que fait chaque Porteur, chaque commande et chaque Coupleur. */
    private void state(List<FilmStep> s, java.util.function.Predicate<Minecraft> done) {
        faire(s, "État", mc -> {
            if (!done.test(mc)) {
                server(mc, (l, p) -> WarehouseService.get(p.server).porters().forEach(x -> LogManager.getLogger("skyzer-film").info("[film] Porteur {} : {}, attend {}, de {} à {} en {} ticks, {}, porte {}, {}",
                        x.id.toString().substring(0, 4), x.cell(), x.waiting, x.path.get(0), x.cell(), x.motion.end() - l.getGameTime(), x.trip == null ? "rien" : x.trip.kind + " " + x.trip.stops, x.cargo, x.problem)));
                server(mc, (l, p) -> {
                    WarehouseNet net = WarehouseService.get(p.server).net(tile(l, PANEL));
                    WarehouseService.get(p.server).orders(net).forEach(o -> LogManager.getLogger("skyzer-film").info("[film] Commande {} : {}/{}, {}, machine {}", o.card.result().key().token(), o.made, o.wanted(), o.cause, o.card.machine()));
                    net.works.stream().filter(w -> w instanceof CouplerBlockEntity).map(w -> (CouplerBlockEntity) w).forEach(w -> LogManager.getLogger("skyzer-film").info("[film] Coupleur {} : {}, {}, {}", w.getBlockPos().subtract(base).toShortString(), w.able(), w.ticket() == null ? "libre" : w.ticket().card().result().key().token() + " " + w.ticket().runs(), w.cause()));
                });
            }
        }, 50);
    }

    /** Une pose devant une machine, puis sa photo pour le wiki. */
    private void look(List<FilmStep> s, String name, String view, double x, double y, double z, int ms) {
        boolean south = z > WORK + .5;
        move(s, name, ms, k -> abs(x + 1.7 - 1.1 * k, y + 1.4 - .25 * k, south ? z + 3.4 - .5 * k : z + 3.6 - .3 * k), k -> abs(x, y + .4, z));
        photo(s, view);
    }

    @Override
    protected void story(List<FilmStep> s) {
        faire(s, "Le hall", mc -> server(mc, (l, p) -> hall(l)), 4000);
        faire(s, "L'entrepôt", mc -> server(mc, this::warehouse), 4000);
        faire(s, "Les machines de Create", mc -> server(mc, this::factory), 3000);
        faire(s, "Le bon sens", mc -> server(mc, (l, p) -> turn(l)), 3000);
        if (!end) {
            first(s);
        }
        view(s, "Caméra libre", true, 200);

        // le second rang
        faire(s, "D'autres machines", mc -> server(mc, this::second), 4000);
        ask(s, SECOND_ROUND, "minecraft:stripped_oak_log", new BlockPos(10, 0, ROW));
        look(s, "La scie", "scie", 10.5, .3, ROW + 1.5, 6000);
        ask(s, SECOND_ROUND, "create:andesite_casing", new BlockPos(13, 0, ROW));
        look(s, "Le déployeur", "deployeur", 13.5, .8, ROW + 1.5, 6000);
        ask(s, SECOND_ROUND, "minecraft:glass_bottle", new BlockPos(15, 0, ROW));
        look(s, "Le vidangeur", "vidangeur", 15.5, .3, ROW + 1.5, 5000);
        ask(s, SECOND_ROUND, "create:blaze_cake", new BlockPos(17, 0, ROW));
        look(s, "Le bec verseur", "bec", 17.5, .8, ROW + 1.5, 6000);
        patience(s, "La seconde tournée", 4, mc -> done(mc, SECOND_ROUND));
        patience(s, "Tout est livré", 2, this::calm);
        move(s, "Fin", 6000, k -> abs(6 + 10 * k, 4.2, 14.2 - k), k -> abs(10 + 3 * k, 1, 5.5));
        photo(s, "fin");
    }

    /** Ce Coupleur a-t-il une commande en main ? */
    /** Le premier rang, la chaîne, les roues et les assembleurs. */
    private void first(List<FilmStep> s) {
        view(s, "Caméra libre", true, 200);
        move(s, "L'atelier", 7000, k -> abs(21 - 9 * k, 4.8 - 1.2 * k, 14.6 - 1.8 * k), k -> abs(13.5 - 1.5 * k, 1, 6));
        photo(s, "atelier");

        // régler la chaîne
        view(s, "Devant la chaîne", false, 200);
        stand(s, "Devant l'entrée, posé", LINE_IN.getX() + 1.5, WORK + 1.9, LINE_IN.getX() + .5, .6, LINE_IN.getZ() + .9, 900);
        faire(s, "Sans bulles de progrès", mc -> mc.getToasts().clear(), 200);
        souple(s, "Le Coupleur d'entrée", mc -> FilmActions.useBlock(mc, at(LINE_IN.getX(), 0, LINE_IN.getZ())), FilmActions::painted, 15_000, 2500);
        photo(s, "coupleur-entree");
        close(s);
        view(s, "Devant le bout de la chaîne", false, 200);
        stand(s, "Devant la sortie, posé", LINE_OUT.getX() + 1.5, WORK + 1.9, LINE_OUT.getX() + .5, .6, LINE_OUT.getZ() + .9, 900);
        souple(s, "Le Coupleur de sortie", mc -> FilmActions.useBlock(mc, at(LINE_OUT.getX(), 0, LINE_OUT.getZ())), FilmActions::painted, 15_000, 2000);
        photo(s, "coupleur-sortie");
        close(s);

        // une recette au hasard, depuis le Panneau
        open(s, "Le Panneau", PANEL, 2.9);
        faire(s, "Chercher la pépite", mc -> page(mc, "var i=document.getElementById('search');i.value='" + name(LUCKY) + "';i.dispatchEvent(new Event('input'));"), 1500);
        pick(s, LUCKY, 1500);
        faire(s, "Neuf", mc -> page(mc, "var i=document.querySelector('#wish input');i.value='9';i.dispatchEvent(new Event('input'));"), 2500);
        photo(s, "hasard");
        faire(s, "Fabriquer les pépites", mc -> page(mc, "document.querySelector('#wish .seve').click();"), 1500);
        faire(s, "En cours", mc -> tab(mc, "orders"), 2500);
        photo(s, "hasard-encours");
        close(s);
        works(s, "Le lavage démarre", WASH);
        look(s, "Le lavage", "lavage", 16.8, .3, ROW + 1.5, 6000);

        // les autres, une par une : la caméra est là quand la machine travaille
        ask(s, FIRST_ROUND, "minecraft:flint", new BlockPos(10, 0, ROW));
        look(s, "La meule", "meule", 10.5, .3, ROW + 1.5, 5000);
        ask(s, FIRST_ROUND, "create:iron_sheet", new BlockPos(12, 0, ROW));
        look(s, "La presse", "presse", 12.5, .8, ROW + 1.5, 6000);
        ask(s, FIRST_ROUND, "create:brass_ingot", new BlockPos(14, 0, ROW));
        look(s, "Le mélangeur", "melangeur", 14.5, .7, ROW + 1.5, 7000);
        ask(s, FIRST_ROUND, "create:crushed_raw_iron", CRUSH_IN);
        look(s, "Les roues de broyage", "roues", CRUSH_OUT.getX() + .5, .9, BACK - .4, 6000);
        ask(s, FIRST_ROUND, "create:potato_cannon", GRID);
        move(s, "Les assembleurs", 7000, k -> abs(GRID.getX() + 5.4 - 1.8 * k, 4.3 - .2 * k, ROW + 1.6), k -> abs(GRID.getX() + 3.4, 1, BACK + .5)); // par-dessus le mélangeur
        photo(s, "assembleurs");
        ask(s, FIRST_ROUND, "create:sturdy_sheet", LINE_IN);
        move(s, "La chaîne d'assemblage", 10_000, k -> abs(5 + 6 * k, 2.1, 8.4), k -> abs(6 + 4 * k, .9, 4.5));
        photo(s, "chaine");
        patience(s, "La première tournée", 5, mc -> done(mc, FIRST_ROUND));
        patience(s, "Les pépites", 3, mc -> done(mc, Map.of(LUCKY, 9)));
        patience(s, "Tout est calme", 2, this::calm);
    }

    private boolean busy(Minecraft mc, BlockPos coupler) {
        server(mc, (l, p) -> yes = this.<CouplerBlockEntity>tile(l, coupler).saveWithoutMetadata().getLong("Loaded") > 0);
        return yes;
    }
}
