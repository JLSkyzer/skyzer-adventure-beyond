package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.craft.AutomationBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.Cards;
import fr.eriniumgroup.skyzer.warehouse.craft.CraftStationBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.CouplerBlock;
import fr.eriniumgroup.skyzer.warehouse.craft.OutputBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageUpgradeItem;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import fr.eriniumgroup.skyzer.warehouse.net.BlockStatus;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackTier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.apache.logging.log4j.LogManager;

import java.util.Arrays;
import java.util.List;

import static fr.eriniumgroup.skyzer.dev.FilmActions.act;
import static fr.eriniumgroup.skyzer.dev.FilmActions.said;
import static fr.eriniumgroup.skyzer.dev.FilmActions.useBlock;
import static fr.eriniumgroup.skyzer.dev.FilmKit.faire;
import static fr.eriniumgroup.skyzer.dev.FilmKit.souple;

/**
 * L'Entrepôt, étape 4 (M25) : deux Stations de craft assemblent des pistons, une carte apprend une recette à quatre hauts
 * fourneaux, et une commande passée au Panneau attend son ingrédient puis repart seule.
 */
class WarehouseCraftScenario extends WarehouseScenario {

    static final int WEST = 2, EAST = 22, RACKS = 2, WORK = 6, FIRST = 4, LAST = 20, TABLE_1 = 5, TABLE_2 = 7, OUT = 18;
    static final int[] MELT = {10, 12, 14, 16};
    private static final BlockPos[] GARAGES = {new BlockPos(1, 0, RACKS), new BlockPos(1, 0, WORK), new BlockPos(23, 0, RACKS), new BlockPos(23, 0, WORK)};
    static final BlockPos PANEL = new BlockPos(4, 0, 10), CARDS = new BlockPos(20, 0, 10);
    private static final String[] STOCK = {"minecraft:oak_planks", "minecraft:cobblestone", "minecraft:iron_ingot", "minecraft:redstone", "minecraft:raw_iron", "minecraft:coal", "minecraft:copper_ingot", "minecraft:oak_log",
            "minecraft:diamond", "minecraft:string", "minecraft:leather", "minecraft:lapis_lazuli", "minecraft:gold_ingot", "minecraft:bone", "create:andesite_alloy", "create:cogwheel"};

    private volatile long delivered;
    private volatile String counted = "";
    private volatile boolean idle, busy;

    WarehouseCraftScenario() {
        this("entrepot-4");
    }

    WarehouseCraftScenario(String id) {
        super(id);
    }

    /** Ce que contiennent les racks au départ. */
    String[] goods() {
        return STOCK;
    }

    void hall(ServerLevel l) {
        for (int x = -4; x <= 28; x++) {
            for (int z = -1; z <= 17; z++) {
                boolean lane = (z == RACKS || z == WORK) && x >= WEST && x <= EAST || (x == WEST || x == EAST) && z >= RACKS && z <= WORK;
                set(l, x, -1, z, (lane ? Blocks.POLISHED_ANDESITE : Blocks.POLISHED_DEEPSLATE).defaultBlockState());
                boolean beam = Math.floorMod(x, 5) == 1;
                set(l, x, 8, z, (beam ? Blocks.STRIPPED_DARK_OAK_LOG : Math.floorMod(x, 5) >= 3 && Math.floorMod(z, 4) <= 1 ? Blocks.SEA_LANTERN : Blocks.DARK_OAK_PLANKS).defaultBlockState());
                if (Math.floorMod(x, 3) == 0 && Math.floorMod(z, 3) == 1) {
                    set(l, x, 3, z, Blocks.LIGHT.defaultBlockState()); // sinon la vidéo est trop sombre
                }
                for (int y = 0; y < 8 && (x == -4 || x == 28 || z == -1 || z == 17); y++) {
                    set(l, x, y, z, (beam ? Blocks.STRIPPED_DARK_OAK_LOG : y == 0 || y == 7 ? Blocks.DEEPSLATE_TILES : Blocks.SMOOTH_STONE).defaultBlockState());
                }
            }
        }
    }

    void warehouse(ServerLevel l, ServerPlayer p) {
        for (int x = FIRST; x <= LAST; x++) {
            for (int y = 0; y < 4; y++) {
                set(l, x, y, RACKS - 1, facing(WarehouseContent.rack(y < 2 ? RackTier.BASE : RackTier.COPPER), Direction.SOUTH));
            }
        }
        for (int x = WEST; x <= EAST; x++) {
            rail(l, x, RACKS);
            rail(l, x, WORK);
        }
        for (int z = RACKS + 1; z < WORK; z++) {
            rail(l, WEST, z);
            rail(l, EAST, z);
        }
        for (int i = 0; i < GARAGES.length; i++) {
            put(l, GARAGES[i], facing(WarehouseContent.GARAGE.get(), i < 2 ? Direction.EAST : Direction.WEST));
        }
        for (int x : new int[] {TABLE_1, TABLE_2}) {
            set(l, x, 0, WORK + 1, facing(WarehouseContent.CRAFT_STATION.get(), Direction.NORTH));
        }
        for (int x : MELT) {
            set(l, x, 0, WORK + 2, Blocks.BLAST_FURNACE.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
            set(l, x, 0, WORK + 1, facing(WarehouseContent.COUPLER.get(), Direction.NORTH).setValue(CouplerBlock.TO, Direction.SOUTH));
        }
        set(l, OUT, 0, WORK + 1, facing(WarehouseContent.OUTPUT.get(), Direction.NORTH));
        put(l, PANEL, facing(WarehouseContent.PANEL.get(), Direction.SOUTH));
        put(l, CARDS, facing(WarehouseContent.AUTOMATION.get(), Direction.SOUTH));
        BlockState cable = WarehouseContent.CABLE.get().defaultBlockState();
        for (int z = WORK + 1; z < PANEL.getZ(); z++) {
            set(l, PANEL.getX(), 0, z, cable);
            set(l, CARDS.getX(), 0, z, cable);
        }
        for (BlockPos q : BlockPos.betweenClosed(at(0, 0, 0), at(EAST + 2, 1, 11))) {
            BlockState st = l.getBlockState(q);
            if (st.is(WarehouseContent.CABLE.get()) || st.is(WarehouseContent.RAIL.get())) {
                l.setBlock(q, Block.updateFromNeighbourShapes(st, l, q), Block.UPDATE_ALL);
            }
        }
        int n = 0;
        for (int i = 0; i < 2; i++) {
            for (String id : goods()) {
                ItemKey k = key(id);
                ((RackBlockEntity) tile(l, new BlockPos(FIRST + n % (LAST - FIRST + 1), 1 + i, RACKS - 1))).handInsert(n++ % 4, k, id.endsWith("raw_iron") ? 192 : 320 + 64L * (n % 5));
            }
        }
        for (BlockPos q : BlockPos.betweenClosed(at(0, 0, 0), at(EAST + 2, 4, 11))) {
            if (l.getBlockEntity(q) instanceof WarehouseBlockEntity be) {
                be.setOwner(p);
                if (be instanceof GarageBlockEntity g) {
                    g.setEnergy(g.capacity());
                    g.setDuty(g.duty().withJobs(true, true, false));
                    g.upgrade(GarageUpgradeItem.Kind.SPEED);
                    g.upgrade(GarageUpgradeItem.Kind.ARM);
                }
            }
        }
        AutomationBlockEntity cards = tile(l, CARDS);
        cards.insert(new ItemStack(WarehouseContent.RECIPE_CARD.get(), 9));
        // déjà écrite : du pain, sans un brin de blé en stock
        ItemKey wheat = key("minecraft:wheat");
        cards.write(Cards.table(l, Arrays.asList(wheat, wheat, wheat, null, null, null, null, null, null)));
    }

    void check(ServerLevel l) {
        WarehouseNet net = WarehouseService.get(l.getServer()).net(tile(l, PANEL));
        long off = net == null ? -1 : net.stores.values().stream().filter(b -> b.status() != BlockStatus.OK).count();
        LogManager.getLogger("skyzer-film").info("[film] entrepôt : {} racks, {} Garages, {} postes, {} blocs en défaut", net == null ? 0 : net.racks.size(), net == null ? 0 : net.garages.size(), net == null ? 0 : net.works.size(), off);
        if (net == null || net.garages.size() != GARAGES.length || net.works.size() != 2 + MELT.length || off != 0) {
            throw new IllegalStateException("entrepôt mal relié");
        }
    }

    static String name(String id) {
        return new ItemStack(FilmActions.item(id)).getHoverName().getString();
    }

    /** Cherche un objet dans le stock de la page ouverte, le clique, puis vide la recherche : le stock n'a que ses cases visibles. */
    void pick(List<FilmStep> s, String id, int ms) {
        faire(s, "Choisir " + id, mc -> act(mc, "[data-f=q]>>" + name(id), ".cell::" + name(id), "[data-f=q]>>"), ms + 500);
    }

    /** Clique des cases de la recette, une à une, comme à la souris. */
    private void cells(List<FilmStep> s, String what, int... cells) {
        for (int c : cells) {
            faire(s, what, mc -> mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId, c, 0, ClickType.PICKUP, mc.player), 220);
        }
    }

    /** Cherche un objet et le clique ; la recherche reste écrite. */
    void find(List<FilmStep> s, String id, int ms) {
        faire(s, "Chercher " + id, mc -> act(mc, "[data-f=q]>>" + name(id)), 1500);
        faire(s, "Choisir " + id, mc -> act(mc, ".cell::" + name(id)), ms);
    }

    static void amount(Minecraft mc, int n) {
        act(mc, ".step .num>>" + n);
    }

    static void go(Minecraft mc) {
        act(mc, ".go");
    }

    /** Une page de la colonne, par la clé de son nom. */
    static void tab(Minecraft mc, String to) {
        act(mc, ".ents button::" + said("warehouse." + to));
    }

    /** Une machine choisie ouvre ses recettes dans JEI, quand il est là : retour à la page. */
    void leaveJei(List<FilmStep> s) {
        faire(s, "Retour de JEI", mc -> {
            if (!FilmActions.webScreenIs(mc, "warehouse_automation")) {
                FilmActions.keyOnScreen(mc, 256);
            }
        }, 1200);
    }

    /** Au moins {@code n} exemplaires livrés au Terminal ou rangés. */
    boolean made(Minecraft mc, String id, long n) {
        server(mc, (l, p) -> {
            OutputBlockEntity out = tile(l, new BlockPos(OUT, 0, WORK + 1));
            delivered = Bins.count(out.bin(), key(id));
            counted = id;
        });
        return id.equals(counted) && delivered >= n;
    }

    private boolean assembling(Minecraft mc) {
        server(mc, (l, p) -> busy = this.<CraftStationBlockEntity>tile(l, new BlockPos(TABLE_1, 0, WORK + 1)).startedAt() >= 0
                || this.<CraftStationBlockEntity>tile(l, new BlockPos(TABLE_2, 0, WORK + 1)).startedAt() >= 0);
        return busy;
    }

    boolean calm(Minecraft mc) {
        server(mc, (l, p) -> {
            WarehouseService service = WarehouseService.get(l.getServer());
            WarehouseNet net = service.net(tile(l, PANEL));
            idle = net != null && service.orders(net).isEmpty();
        });
        return idle && idle(mc);
    }

    void close(List<FilmStep> s) {
        faire(s, "Écran refermé", mc -> mc.player.closeContainer(), 100);
        view(s, "Caméra libre", true, 100);
    }

    void open(List<FilmStep> s, String name, BlockPos at, double back) {
        view(s, "Devant le bloc", false, 200);
        faire(s, "Discussion vidée", mc -> mc.gui.getChat().clearMessages(false), 50);
        stand(s, "Devant le bloc, posé", at.getX() + .5, at.getZ() + back, at.getX() + .5, .9, at.getZ() + .5, 900);
        souple(s, name, mc -> useBlock(mc, at(at.getX(), 0, at.getZ())), FilmActions::painted, 15_000, 2000);
    }

    @Override
    protected void story(List<FilmStep> s) {
        BlockPos table = new BlockPos(TABLE_1, 0, WORK + 1);
        faire(s, "Le hall", mc -> server(mc, (l, p) -> hall(l)), 4000);
        faire(s, "L'entrepôt", mc -> server(mc, this::warehouse), 6000);
        faire(s, "Contrôle", mc -> server(mc, (l, p) -> check(l)), 500);
        view(s, "Caméra libre", true, 200);
        move(s, "L'atelier", 7000, k -> abs(24 - 14 * k, 4.6, 14 - 1.5 * k), k -> abs(15 - 4 * k, 1, 5));
        photo(s, "atelier");

        // la Station de craft
        open(s, "La Station de craft", table, 2.9);
        photo(s, "station-vide");
        pick(s, "minecraft:oak_planks", 500);
        cells(s, "Des planches", 0, 1, 2);
        pick(s, "minecraft:cobblestone", 500);
        cells(s, "De la pierre", 3, 5, 6, 8);
        pick(s, "minecraft:iron_ingot", 500);
        cells(s, "Du fer", 4);
        pick(s, "minecraft:redstone", 500);
        cells(s, "De la redstone", 7);
        faire(s, "Le résultat", mc -> {}, 1500);
        faire(s, "Combien", mc -> amount(mc, 128), 1500);
        photo(s, "station-prete");
        faire(s, "Fabriquer", WarehouseCraftScenario::go, 1200);
        faire(s, "En cours", mc -> tab(mc, "order.running"), 2500);
        photo(s, "station-encours");
        close(s);
        follow(s, "Les ingrédients", 1.2, 3, 7.5, this::assembling);
        photo(s, "ingredients");
        move(s, "Elle assemble", 14_000, k -> abs(7.6 - 1.4 * k, 2.6 - .3 * k, 10 - .5 * k), k -> abs(6.4, .9, 7.5));
        photo(s, "assemble");
        until(s, "Les pistons", 160, true, mc -> made(mc, "minecraft:piston", 128));
        stand(s, "Le Terminal", OUT + 2.2, 10.6, OUT + .5, .6, 7.5, 2500);
        photo(s, "terminal");

        // une carte pour les hauts fourneaux
        open(s, "La Station d'automatisation", CARDS, 2.9);
        photo(s, "automatisation");
        faire(s, "Une carte à écrire", mc -> tab(mc, "card.new"), 900);
        faire(s, "La machine", mc -> act(mc, ".picks .pick::" + name("minecraft:blast_furnace")), 2000);
        leaveJei(s);
        pick(s, "minecraft:raw_iron", 500);
        cells(s, "Ce qui entre", 0);
        pick(s, "minecraft:iron_ingot", 500);
        cells(s, "Ce qui sort", 9);
        faire(s, "La recette", mc -> {}, 1500);
        photo(s, "carte-prete");
        faire(s, "Écrire la carte", WarehouseCraftScenario::go, 1200);
        faire(s, "Les cartes", mc -> tab(mc, "card.cards"), 1200);
        faire(s, "Choisir la carte", mc -> act(mc, ".grid .tile::" + name("minecraft:iron_ingot")), 1500);
        faire(s, "Combien", mc -> amount(mc, 48), 1500);
        photo(s, "carte-commande");
        faire(s, "Fabriquer", WarehouseCraftScenario::go, 1200);
        close(s);
        move(s, "Quatre fourneaux", 12_000, k -> abs(18 - 6 * k, 3.4, 13), k -> abs(15 - 3 * k, .8, 7.6));
        photo(s, "fourneaux");
        until(s, "Ils se partagent le travail", 85, false, mc -> made(mc, "minecraft:iron_ingot", 48));
        until(s, "La fonte, suite", 85, false, mc -> made(mc, "minecraft:iron_ingot", 48));
        until(s, "Le dernier lingot", 85, true, mc -> made(mc, "minecraft:iron_ingot", 48));

        // une commande sans ingrédient, depuis le Panneau
        open(s, "Le Panneau", PANEL, 2.9);
        faire(s, "Le stock", mc -> tab(mc, "panel.stock"), 900);
        pick(s, "minecraft:bread", 1500);
        photo(s, "panneau-zero");
        faire(s, "Combien", mc -> amount(mc, 16), 1200);
        faire(s, "Fabriquer", WarehouseCraftScenario::go, 1500);
        photo(s, "panneau-attend");
        faire(s, "En cours", mc -> tab(mc, "order.running"), 3000);
        photo(s, "panneau-encours");
        faire(s, "L'ingrédient arrive", mc -> server(mc, (l, p) -> ((RackBlockEntity) tile(l, new BlockPos(LAST, 3, RACKS - 1))).handInsert(3, key("minecraft:wheat"), 64)), 9000);
        photo(s, "panneau-repart");
        close(s);
        move(s, "Tout le monde travaille", 10_000, k -> abs(4 + 14 * k, 4.8, 14.4), k -> abs(9 + 5 * k, .9, 5));
        until(s, "Fini", 80, true, this::calm);
        photo(s, "fin");
        faire(s, "Compte", mc -> server(mc, (l, p) -> {
            WarehouseNet net = WarehouseService.get(p.server).net(tile(l, PANEL));
            LogManager.getLogger("skyzer-film").info("[film] circulation : {} passage(s) en force", net.traffic.forced());
        }), 500);
    }
}
