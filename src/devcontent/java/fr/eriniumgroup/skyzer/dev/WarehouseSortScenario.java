package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.client.warehouse.ClientPorters;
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
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageUpgradeItem;
import fr.eriniumgroup.skyzer.warehouse.net.BlockStatus;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlock;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.port.PortMode;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackTier;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rail.RailBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.apache.logging.log4j.LogManager;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.function.Predicate;

import static fr.eriniumgroup.skyzer.dev.FilmActions.page;
import static fr.eriniumgroup.skyzer.dev.FilmActions.useBlock;
import static fr.eriniumgroup.skyzer.dev.FilmKit.faire;
import static fr.eriniumgroup.skyzer.dev.FilmKit.souple;

/**
 * L'Entrepôt, étape 3 (M24) : un entrepôt en désordre qui se range seul, un coffre vidé, un surplus renvoyé par la Vigie, un
 * compacteur, un Casier, des câbles cachés, et une travée ajoutée avec le mode construction.
 */
final class WarehouseSortScenario extends WarehouseScenario {

    private static final int FIRST = 4, LAST = 20, WEST = 2, EAST = 21, A = 2, B = 6, NEW = 24, NEW_END = 27;
    private static final BlockPos[] GARAGES = {new BlockPos(1, 0, A), new BlockPos(1, 0, B), new BlockPos(22, 0, A)};
    private static final BlockPos HUB = new BlockPos(2, 0, 9), PANEL = new BlockPos(6, 0, 9), IN = new BlockPos(9, 0, 7), OUT = new BlockPos(15, 0, 7), VIGIE = new BlockPos(14, 0, 7),
            LOCKER = new BlockPos(17, 1, 5), COMPACTOR = new BlockPos(12, 1, 5);
    private static final String[][] FAMILIES = {
            {"minecraft:iron_ingot", "minecraft:coal", "minecraft:redstone", "minecraft:copper_ingot", "minecraft:lapis_lazuli", "minecraft:diamond", "minecraft:gold_ingot", "minecraft:emerald"},
            {"minecraft:cobblestone", "minecraft:oak_log", "minecraft:oak_planks", "minecraft:glass", "minecraft:sand", "minecraft:gravel", "minecraft:white_wool", "minecraft:sandstone"},
            {"minecraft:bone", "minecraft:string", "minecraft:leather", "minecraft:wheat_seeds", "minecraft:oak_sapling", "minecraft:poppy", "minecraft:feather", "minecraft:slime_ball"},
            {"create:cogwheel", "create:electron_tube", "create:andesite_alloy", "create:shaft", "create:fluid_pipe", "create:mechanical_press", "create:belt_connector", "create:large_cogwheel"}};

    private volatile boolean delivered;

    WarehouseSortScenario() {
        super("entrepot-3");
    }

    private void hall(ServerLevel l) {
        for (int x = -4; x <= 31; x++) {
            for (int z = -1; z <= 17; z++) {
                boolean lane = (z == A || z == B) && x >= WEST && x <= EAST;
                set(l, x, -1, z, (lane ? Blocks.POLISHED_ANDESITE : Blocks.POLISHED_DEEPSLATE).defaultBlockState());
                boolean beam = Math.floorMod(x, 5) == 1;
                set(l, x, 8, z, (beam ? Blocks.STRIPPED_DARK_OAK_LOG : Math.floorMod(x, 5) >= 3 && Math.floorMod(z, 4) <= 1 ? Blocks.SEA_LANTERN : Blocks.DARK_OAK_PLANKS).defaultBlockState());
                for (int y = 0; y < 8 && (x == -4 || x == 31 || z == -1 || z == 17); y++) {
                    set(l, x, y, z, (beam ? Blocks.STRIPPED_DARK_OAK_LOG : y == 0 || y == 7 ? Blocks.DEEPSLATE_TILES : Blocks.SMOOTH_STONE).defaultBlockState());
                }
            }
        }
    }

    private void rail(ServerLevel l, int x, int z) {
        set(l, x, 0, z, WarehouseContent.RAIL.get().defaultBlockState().setValue(RailBlock.CABLE, true));
    }

    private void put(ServerLevel l, BlockPos p, BlockState s) {
        set(l, p.getX(), p.getY(), p.getZ(), s);
    }

    @SuppressWarnings("unchecked")
    private <T> T tile(ServerLevel l, BlockPos p) {
        return (T) l.getBlockEntity(at(p.getX(), p.getY(), p.getZ()));
    }

    private void warehouse(ServerLevel l, ServerPlayer p) {
        for (int x = FIRST; x <= LAST; x++) {
            for (int y = 0; y < 3; y++) {
                set(l, x, y, A - 1, facing(WarehouseContent.rack(RackTier.BASE), Direction.SOUTH));
                if (y < 2) {
                    set(l, x, y, B - 1, facing(WarehouseContent.rack(RackTier.BASE), Direction.SOUTH));
                }
            }
        }
        for (int x = NEW; x <= NEW_END; x++) {
            for (int y = 0; y < 2; y++) {
                set(l, x, y, B - 1, facing(WarehouseContent.rack(RackTier.BASE), Direction.SOUTH));
            }
        }
        put(l, LOCKER, facing(WarehouseContent.LOCKER.get(), Direction.SOUTH));
        put(l, COMPACTOR, facing(WarehouseContent.COMPACTOR.get(), Direction.SOUTH));
        for (int x = WEST; x <= EAST; x++) {
            rail(l, x, A);
            rail(l, x, B);
        }
        for (int z = A + 1; z < HUB.getZ(); z++) {
            rail(l, WEST, z);
            if (z < B) {
                rail(l, EAST, z);
            }
        }
        for (int i = 0; i < GARAGES.length; i++) {
            put(l, GARAGES[i], facing(WarehouseContent.GARAGE.get(), i < 2 ? Direction.EAST : Direction.WEST));
        }
        put(l, HUB, facing(WarehouseContent.HUB.get(), Direction.NORTH));
        put(l, PANEL, facing(WarehouseContent.PANEL.get(), Direction.SOUTH));
        BlockState cable = WarehouseContent.CABLE.get().defaultBlockState();
        for (int x = WEST + 1; x <= PANEL.getX(); x++) {
            set(l, x, 0, HUB.getZ() - 1, cable);
        }
        for (int x = IN.getX() + 1; x < VIGIE.getX(); x++) {
            set(l, x, 0, B + 1, cable);
        }
        put(l, IN, facing(WarehouseContent.IMPORTER.get(), Direction.NORTH).setValue(PortBlock.TO, Direction.SOUTH));
        put(l, OUT, facing(WarehouseContent.EXPORTER.get(), Direction.NORTH).setValue(PortBlock.TO, Direction.SOUTH));
        put(l, VIGIE, VigieContent.STOCK_WATCHER.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        put(l, VIGIE.above(), Blocks.REDSTONE_LAMP.defaultBlockState());
        BlockState chest = Blocks.CHEST.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
        put(l, IN.south(), chest);
        put(l, OUT.south(), chest);
        for (BlockPos q : BlockPos.betweenClosed(at(0, 0, 0), at(NEW_END, 1, 10))) {
            BlockState st = l.getBlockState(q);
            if (st.is(WarehouseContent.CABLE.get()) || st.is(WarehouseContent.RAIL.get())) {
                l.setBlock(q, Block.updateFromNeighbourShapes(st, l, q), Block.UPDATE_ALL);
            }
        }
        Random r = new Random(5);
        int[] n = new int[FAMILIES.length];
        for (BlockPos q : BlockPos.betweenClosed(at(0, 0, 0), at(NEW_END, 3, 10))) {
            if (!(l.getBlockEntity(q) instanceof WarehouseBlockEntity be)) {
                continue;
            }
            be.setOwner(p);
            if (be instanceof GarageBlockEntity g) {
                g.setEnergy(g.capacity());
                g.setDuty(g.duty().withJobs(true, true, false));
                for (int i = 0; i < GarageUpgradeItem.MAX; i++) {
                    g.upgrade(GarageUpgradeItem.Kind.SPEED);
                    g.upgrade(GarageUpgradeItem.Kind.ARM);
                }
            } else if (be instanceof RackBlockEntity rack && q.getX() < base.getX() + NEW && r.nextInt(100) < 40) {
                int f = r.nextInt(FAMILIES.length);
                ItemKey k = key(FAMILIES[f][n[f]++ % FAMILIES[f].length]);
                rack.handInsert(r.nextInt(4), k, k.maxStack() * (1L + r.nextInt(3)));
            }
        }
        ShelfBlockEntity locker = tile(l, LOCKER);
        for (Item i : new Item[] {Items.DIAMOND_SWORD, Items.IRON_SWORD, Items.GOLDEN_SWORD, Items.BOW, Items.CROSSBOW, Items.TRIDENT, Items.DIAMOND_PICKAXE, Items.IRON_PICKAXE, Items.GOLDEN_AXE, Items.DIAMOND_HELMET,
                Items.DIAMOND_CHESTPLATE, Items.IRON_LEGGINGS, Items.GOLDEN_BOOTS, Items.SHIELD}) {
            locker.handInsert(0, ItemKey.of(new ItemStack(i)), 1);
        }
        LogManager.getLogger("skyzer-film").info("[film] Casier : {} cases prises", locker.usedCases());
        PortBlockEntity out = tile(l, OUT);
        out.choose(new ItemStack(Items.COBBLED_DEEPSLATE));
        out.setMode(PortMode.WITH_SIGNAL);
        out.setKeep(128);
        VigieBlockEntity vigie = tile(l, VIGIE);
        vigie.applySettings(new VigieSettings(List.of(new Condition(new WatchedItem(new ResourceLocation("cobbled_deepslate"), Optional.empty(), false), Comparison.GT, 128)), Combinator.AND, OutputMode.BINARY,
                Optional.empty(), 0, 1000, 20));
    }

    private static ItemKey key(String id) {
        return ItemKey.of(new ItemStack(FilmActions.item(id)));
    }

    private void fill(ServerLevel l) {
        ChestBlockEntity c = tile(l, IN.south());
        for (int i = 0; i < 9; i++) {
            c.setItem(i, new ItemStack(FilmActions.item(FAMILIES[i % 4][i % 8]), 64));
        }
        for (int i = 0; i < 5; i++) {
            c.setItem(12 + i, new ItemStack(Items.COBBLED_DEEPSLATE, 64));
        }
        ((PortBlockEntity) tile(l, IN)).setMode(PortMode.ALWAYS);
    }

    private void check(ServerLevel l, int bad) {
        WarehouseNet net = WarehouseService.get(l.getServer()).net(tile(l, HUB));
        long off = net == null ? -1 : net.stores.values().stream().filter(b -> b.status() != BlockStatus.OK).count();
        LogManager.getLogger("skyzer-film").info("[film] entrepôt : {} racks, {} Garages, {} blocs en défaut", net == null ? 0 : net.racks.size(), net == null ? 0 : net.garages.size(), off);
        if (net == null || net.garages.size() != GARAGES.length || off != bad) {
            throw new IllegalStateException("entrepôt mal relié");
        }
    }

    private void hold(List<FilmStep> s, String name, Item item, int n, int ms) {
        faire(s, name, mc -> server(mc, (l, p) -> p.getInventory().setItem(p.getInventory().selected, new ItemStack(item, n))), ms);
    }

    private void use(List<FilmStep> s, String name, int x, int y, int z, int ms) {
        faire(s, name, mc -> useBlock(mc, at(x, y, z)), ms);
    }

    /** Attend, caméra posée, que le monde soit comme on veut ; au-delà de {@code seconds}, le film échoue ou continue. */
    private void until(List<FilmStep> s, String name, int seconds, boolean must, Predicate<Minecraft> done) {
        long[] from = new long[1];
        s.add(FilmStep.of(name, mc -> from[0] = System.nanoTime()).until(mc -> {
            if (done.test(mc)) {
                return true;
            }
            if (System.nanoTime() - from[0] > seconds * 1e9) {
                LogManager.getLogger("skyzer-film").warn("[film] {} : pas fini en {} s", name, seconds);
                if (must) {
                    throw new IllegalStateException(name + " : rien en " + seconds + " s");
                }
                return true;
            }
            return false;
        }).hold(0));
    }

    private void openPanel(List<FilmStep> s, String name) {
        view(s, "Devant le Panneau", false, 200);
        faire(s, "Discussion vidée", mc -> mc.gui.getChat().clearMessages(false), 50);
        stand(s, "Devant le Panneau, posé", PANEL.getX() + .5, PANEL.getZ() + 2.9, PANEL.getX() + .5, 1, PANEL.getZ() + .5, 900);
        souple(s, name, mc -> useBlock(mc, at(PANEL.getX(), 0, PANEL.getZ())), FilmActions::painted, 15_000, 3500);
    }

    @Override
    protected void story(List<FilmStep> s) {
        faire(s, "Le hall", mc -> server(mc, (l, p) -> hall(l)), 4000);
        faire(s, "L'entrepôt", mc -> server(mc, this::warehouse), 6000);
        faire(s, "Contrôle", mc -> server(mc, (l, p) -> check(l, 0)), 500);
        view(s, "Caméra libre", true, 200);

        // le désordre, puis le tri
        move(s, "En désordre", 7000, k -> abs(5 + 11 * k, 4.5, 12.2), k -> abs(5.6 + 11 * k, 1.3, 4));
        photo(s, "desordre");
        openPanel(s, "Le plan avant");
        photo(s, "plan-avant");
        faire(s, "Trier", mc -> page(mc, "document.getElementById('tidy').click();"), 2500);
        photo(s, "trier");
        faire(s, "Écran refermé", mc -> mc.player.closeContainer(), 100);
        view(s, "Caméra libre", true, 100);
        follow(s, "Il trie", -1.8, 3.3, 4.7, mc -> after(mc, 14));
        photo(s, "il-trie");
        move(s, "Devant tout l'entrepôt", 1500, k -> abs(12.5, 5.6, 14.2), k -> abs(12.5, .9, 3.6));
        // le lanceur coupe une étape à 90 s : le tri dure plus, il tient sur deux
        until(s, "Le tri en accéléré", 80, false, this::idle);
        until(s, "Le tri, suite", 80, false, this::idle);
        photo(s, "trie");
        openPanel(s, "Le plan après");
        photo(s, "plan-apres");
        faire(s, "Écran refermé", mc -> mc.player.closeContainer(), 100);

        // Importeur, Vigie, Exporteur
        view(s, "Caméra libre", true, 100);
        faire(s, "Un coffre plein", mc -> server(mc, (l, p) -> fill(l)), 100);
        move(s, "L'Importeur", 9000, k -> abs(6.4 + 1.6 * k, 2.3, 10.8), k -> abs(9.3, .7, 7.2));
        photo(s, "importeur");
        view(s, "Devant l'Importeur", false, 200);
        stand(s, "Posé", 8.2, 11, 9.4, .8, 7.6, 600);
        souple(s, "Son écran", mc -> useBlock(mc, at(IN.getX(), 0, IN.getZ())), FilmActions::painted, 15_000, 3000);
        photo(s, "importeur-ecran");
        faire(s, "Écran refermé", mc -> mc.player.closeContainer(), 100);
        view(s, "Caméra libre", true, 100);
        stand(s, "La Vigie", 13.2, 11, 14.8, .9, 7.5, 200);
        until(s, "Le signal", 90, true, mc -> mc.level.getBlockState(at(VIGIE.getX(), 1, VIGIE.getZ())).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT));
        faire(s, "La lampe s'allume", mc -> {}, 2500);
        photo(s, "vigie");
        until(s, "Le surplus arrive", 90, true, mc -> {
            // lu sur le fil du serveur : ailleurs, le jeu répond toujours « aucun bloc »
            server(mc, (l, p) -> delivered = l.getBlockEntity(at(OUT.getX(), 0, OUT.getZ() + 1)) instanceof ChestBlockEntity c && !c.isEmpty());
            return delivered;
        });
        faire(s, "Le surplus", mc -> {}, 2500);
        view(s, "Devant l'Exporteur", false, 200);
        stand(s, "Posé", 16, 11, 15.4, .8, 7.6, 600);
        souple(s, "Le coffre", mc -> useBlock(mc, at(OUT.getX(), 0, OUT.getZ() + 1)), mc -> mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>, 8000, 2200);
        faire(s, "Coffre refermé", mc -> mc.player.closeContainer(), 200);
        souple(s, "Son écran", mc -> useBlock(mc, at(OUT.getX(), 0, OUT.getZ())), FilmActions::painted, 15_000, 3000);
        photo(s, "exporteur-ecran");
        faire(s, "Écran refermé", mc -> mc.player.closeContainer(), 100);

        // compacteur et Casier
        stand(s, "Le compacteur", 12.5, 8.2, 12.5, 1.5, 6, 800);
        hold(s, "Des lingots", Items.IRON_INGOT, 64, 600);
        use(s, "Déposés", COMPACTOR.getX(), COMPACTOR.getY(), COMPACTOR.getZ(), 1500);
        photo(s, "compacteur");
        hold(s, "Des blocs", Items.IRON_BLOCK, 20, 600);
        use(s, "Déposés", COMPACTOR.getX(), COMPACTOR.getY(), COMPACTOR.getZ(), 2500);
        photo(s, "compacteur-plein");
        hold(s, "Main vide", Items.AIR, 0, 100);
        stand(s, "Le Casier", 17.5, 8.2, 17.5, 1.5, 6, 3000);
        photo(s, "casier");

        // façades
        stand(s, "Des câbles à nu", 11.5, 10.4, 11.8, .4, 7.5, 1800);
        photo(s, "cables");
        hold(s, "Une bibliothèque", Items.BOOKSHELF, 8, 700);
        for (int x = IN.getX() + 1; x < VIGIE.getX(); x++) {
            use(s, "Caché", x, 0, B + 1, 650);
        }
        photo(s, "facades");
        faire(s, "Toujours relié", mc -> server(mc, (l, p) -> check(l, 0)), 1200);

        // mode construction
        hold(s, "Un câble en main", WarehouseContent.CABLE_ITEM.get(), 8, 100);
        stand(s, "La travée oubliée", 23.6, 9.6, 24.2, .6, 5.5, 1800);
        photo(s, "travee");
        faire(s, "Mode construction", mc -> build(mc), 3000);
        photo(s, "construction-cable");
        use(s, "Câble", 23, -1, B - 1, 800);
        use(s, "Câble", 22, -1, B - 1, 2200);
        photo(s, "construction-relie");
        hold(s, "Des rails", WarehouseContent.RAIL_ITEM.get(), 16, 2200);
        photo(s, "construction-rail");
        for (int x = EAST + 1; x <= NEW_END; x++) {
            use(s, "Rail", x, -1, B, 550);
        }
        faire(s, "Tout est desservi", mc -> server(mc, (l, p) -> check(l, 0)), 2000);
        photo(s, "construction-fini");
        hold(s, "Des racks", WarehouseContent.rack(RackTier.BASE).asItem(), 8, 2500);
        photo(s, "construction-rack");
        faire(s, "Mode construction fermé", mc -> build(mc), 300);
        hold(s, "Main vide", Items.AIR, 0, 100);
        view(s, "Caméra libre", true, 100);
        move(s, "Rangé", 10_000, k -> abs(26 - 20 * k, 4 + 1.5 * k, 12.5 + 2 * k), k -> abs(19 - 10 * k, 1.4, 3.5));
        photo(s, "fin");
        faire(s, "Compte", mc -> server(mc, (l, p) -> {
            WarehouseNet net = WarehouseService.get(p.server).net(tile(l, HUB));
            LogManager.getLogger("skyzer-film").info("[film] circulation : {} passage(s) en force", net.traffic.forced());
        }), 500);
    }

    private long since;

    /** Vrai {@code seconds} après le premier appel. */
    private boolean after(Minecraft mc, double seconds) {
        since = since == 0 ? System.nanoTime() : since;
        return System.nanoTime() - since > seconds * 1e9 || ClientPorters.tracks().isEmpty();
    }

    private static void build(Minecraft mc) {
        key(Arrays.stream(mc.options.keyMappings).filter(k -> k.getName().equals("key.skyzer_beyond.build_view")).findFirst().orElseThrow());
    }
}
