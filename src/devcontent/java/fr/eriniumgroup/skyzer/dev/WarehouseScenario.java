package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.client.warehouse.ClientPorters;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlock;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.porter.Pose;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackTier;
import fr.eriniumgroup.skyzer.warehouse.rail.RailBlock;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleFunction;
import java.util.function.Predicate;

import static fr.eriniumgroup.skyzer.dev.FilmActions.cmd;
import static fr.eriniumgroup.skyzer.dev.FilmActions.keyOnScreen;
import static fr.eriniumgroup.skyzer.dev.FilmActions.page;
import static fr.eriniumgroup.skyzer.dev.FilmActions.quickMove;
import static fr.eriniumgroup.skyzer.dev.FilmActions.useBlock;
import static fr.eriniumgroup.skyzer.dev.FilmKit.faire;
import static fr.eriniumgroup.skyzer.dev.FilmKit.souple;

/** L'Entrepôt (M22) : un hall, 55 racks, un robot suivi par la caméra, un dépôt et une demande au Hub. */
final class WarehouseScenario implements FilmScenario {

    private static final int HIGH = 5, FIRST = 2, LAST = 12, TURN = 14, LINE = 2, END = 5;
    private static final String[] STOCK = {"minecraft:cobblestone", "minecraft:oak_log", "minecraft:oak_planks", "minecraft:coal", "minecraft:redstone", "minecraft:copper_ingot",
            "minecraft:lapis_lazuli", "minecraft:glass", "minecraft:bread", "minecraft:quartz", "minecraft:emerald", "minecraft:slime_ball", "minecraft:ender_pearl", "minecraft:bone",
            "minecraft:string", "minecraft:leather", "minecraft:sugar_cane", "minecraft:sand", "minecraft:gravel", "minecraft:amethyst_shard", "minecraft:blaze_rod", "minecraft:carrot",
            "minecraft:brick", "minecraft:obsidian", "minecraft:glowstone_dust", "minecraft:gunpowder", "minecraft:iron_block", "minecraft:gold_ingot", "create:brass_ingot", "create:andesite_alloy",
            "create:cogwheel", "create:electron_tube", "botania:manasteel_ingot", "ad_astra:steel_ingot", "ae2:certus_quartz_crystal", "minecraft:paper", "minecraft:book", "minecraft:arrow",
            "minecraft:apple", "minecraft:honeycomb", "minecraft:clay_ball", "minecraft:wheat"};

    private volatile BlockPos base;
    private int number;
    private Vec3 eye, look;
    private long last;

    @Override
    public String id() {
        return "entrepot";
    }

    @Override
    public boolean titre() {
        return true;
    }

    @Override
    public boolean login() {
        return true;
    }

    private void photo(List<FilmStep> s, String name) {
        MenusScenario.photo(s, "film-entrepot", ++number, name);
    }

    // --- décor ---

    private BlockPos at(int x, int y, int z) {
        return base.offset(x, y, z);
    }

    private void set(ServerLevel l, int x, int y, int z, BlockState st) {
        l.setBlock(at(x, y, z), st, Block.UPDATE_ALL);
    }

    private static BlockState facing(Block b, Direction d) {
        return b.defaultBlockState().setValue(WarehouseBlock.FACING, d);
    }

    private void hall(ServerLevel l) {
        for (int x = -4; x <= 19; x++) {
            for (int z = -2; z <= 14; z++) {
                boolean lane = z >= 1 && z <= 3 && x <= TURN + 1 || x >= TURN - 1 && x <= TURN + 1 && z <= END + 1;
                set(l, x, -1, z, (lane ? Blocks.POLISHED_ANDESITE : Blocks.POLISHED_DEEPSLATE).defaultBlockState());
                boolean wall = x == -4 || x == 19 || z == -2 || z == 14, beam = Math.floorMod(x, 5) == 1;
                for (int y = 0; y <= 8; y++) {
                    if (wall) {
                        boolean post = beam && (z == -2 || z == 14) || (x == -4 || x == 19) && Math.floorMod(z, 5) == 3;
                        set(l, x, y, z, (post ? Blocks.STRIPPED_DARK_OAK_LOG : y == 0 || y == 7 ? Blocks.DEEPSLATE_TILES : Blocks.SMOOTH_STONE).defaultBlockState());
                    }
                }
                set(l, x, 8, z, (beam ? Blocks.STRIPPED_DARK_OAK_LOG : Math.floorMod(x, 5) == 3 && Math.floorMod(z, 4) == 1 ? Blocks.SEA_LANTERN : Blocks.DARK_OAK_PLANKS).defaultBlockState());
            }
        }
    }

    private void warehouse(ServerLevel l, ServerPlayer p) {
        for (int x = FIRST; x <= LAST; x++) {
            for (int y = 0; y < HIGH; y++) {
                set(l, x, y, LINE - 1, facing(WarehouseContent.rack(RackTier.BASE), Direction.SOUTH));
                if (x <= 4 && y < 2) {
                    set(l, x, y, LINE + 1, facing(WarehouseContent.rack(RackTier.BASE), Direction.NORTH));
                }
            }
        }
        set(l, 0, 0, LINE, facing(WarehouseContent.GARAGE.get(), Direction.EAST));
        set(l, TURN, 0, END + 1, facing(WarehouseContent.HUB.get(), Direction.NORTH));
        BlockState rail = WarehouseContent.RAIL.get().defaultBlockState();
        for (int x = 1; x <= TURN; x++) {
            set(l, x, 0, LINE, x == 3 ? rail.setValue(RailBlock.CABLE, true) : rail);
        }
        for (int z = LINE; z <= END; z++) {
            set(l, TURN, 0, z, rail.setValue(RailBlock.CABLE, true));
        }
        for (int[] c : new int[][] {{0, 1}, {1, 1}, {13, 1}, {14, 1}}) {
            set(l, c[0], 0, c[1], WarehouseContent.CABLE.get().defaultBlockState());
        }
        for (BlockPos q : BlockPos.betweenClosed(at(0, 0, 0), at(TURN, 0, END + 1))) {
            BlockState st = l.getBlockState(q);
            if (st.is(WarehouseContent.CABLE.get()) || st.is(WarehouseContent.RAIL.get())) {
                l.setBlock(q, Block.updateFromNeighbourShapes(st, l, q), Block.UPDATE_ALL);
            }
        }
        java.util.Random r = new java.util.Random(7);
        int next = 0;
        for (int y = 0; y < HIGH; y++) {
            for (int x = FIRST; x <= LAST; x++) {
                RackBlockEntity be = (RackBlockEntity) l.getBlockEntity(at(x, y, LINE - 1));
                for (int slot = 0; slot < 4; slot++) {
                    Item it = x == 4 && y == 4 && slot == 1 ? Items.DIAMOND : x == 9 && y == 3 && slot == 0 ? Items.IRON_INGOT : r.nextInt(4) == 0 ? Items.AIR : FilmActions.item(STOCK[next++ % STOCK.length]);
                    if (it != Items.AIR) {
                        ItemKey k = ItemKey.of(new ItemStack(it));
                        be.handInsert(slot, k, (1 + r.nextInt(7)) * (long) k.maxStack() + (it == Items.DIAMOND ? 0 : r.nextInt(k.maxStack())));
                    }
                }
            }
        }
        for (int[] c : new int[][] {{0, 0, LINE}, {TURN, 0, END + 1}}) {
            ((WarehouseBlockEntity) l.getBlockEntity(at(c[0], c[1], c[2]))).setOwner(p);
        }
        GarageBlockEntity g = (GarageBlockEntity) l.getBlockEntity(at(0, 0, LINE));
        g.setEnergy(g.capacity());
    }

    private void server(Minecraft mc, java.util.function.BiConsumer<ServerLevel, ServerPlayer> r) {
        var srv = mc.getSingleplayerServer();
        srv.execute(() -> r.accept(srv.overworld(), srv.getPlayerList().getPlayers().get(0)));
    }

    // --- caméra ---

    private void aim(Minecraft mc, Vec3 e, Vec3 to) {
        Vec3 d = to.subtract(e);
        mc.player.getAbilities().flying = true;
        mc.player.setDeltaMovement(Vec3.ZERO);
        mc.player.absMoveTo(e.x, e.y - mc.player.getEyeHeight(), e.z, FilmKit.lacet(d.x, d.z), FilmKit.tangage(d.x, d.y, d.z));
    }

    private Vec3 abs(double x, double y, double z) {
        return new Vec3(base.getX() + x, base.getY() + y, base.getZ() + z);
    }

    /** Travelling d'un point à un autre, départ et arrivée en douceur. */
    private void move(List<FilmStep> s, String name, int ms, DoubleFunction<Vec3> e, DoubleFunction<Vec3> to) {
        long[] start = new long[1];
        s.add(FilmStep.of(name, mc -> start[0] = System.nanoTime()).until(mc -> {
            double t = Mth.clamp((System.nanoTime() - start[0]) / 1e6 / ms, 0, 1), k = t * t * (3 - 2 * t);
            aim(mc, e.apply(k), to.apply(k));
            return t >= 1;
        }).hold(0));
    }

    /** Suit le robot jusqu'à ce que {@code done} soit vrai, 60 s au plus. */
    private void follow(List<FilmStep> s, String name, double dx, double dy, double dz, Predicate<Minecraft> done) {
        long[] start = new long[1];
        s.add(FilmStep.of(name, mc -> {
            start[0] = last = System.nanoTime();
            eye = null;
        }).until(mc -> {
            var tracks = ClientPorters.tracks().values().iterator();
            long now = System.nanoTime();
            if (tracks.hasNext()) {
                Pose p = tracks.next().motion().at(ClientPorters.now(mc.level, mc.getFrameTime()));
                Vec3 to = new Vec3(p.x(), p.y() + .7 + p.mast() * .85, p.z()), e = new Vec3(p.x() + dx, p.y() + dy + p.mast() * .8, base.getZ() + dz + Math.max(0, p.z() - base.getZ() - LINE - .5) * .9);
                double k = eye == null ? 1 : 1 - Math.exp(-(now - last) / 1e9 * 3.2);
                eye = eye == null ? e : eye.lerp(e, k);
                look = look == null || k == 1 ? to : look.lerp(to, Math.min(1, k * 1.8));
                aim(mc, eye, look);
            }
            last = now;
            return now - start[0] > 60e9 || now - start[0] > 3e9 && done.test(mc);
        }).hold(0));
    }

    private boolean idle(Minecraft mc) {
        return WarehouseService.get(mc.getSingleplayerServer()).porters().stream().allMatch(p -> p.trip == null && p.cargo.isEmpty());
    }

    private void view(List<FilmStep> s, String name, boolean free, int ms) {
        faire(s, name, mc -> {
            cmd(mc, "gamemode " + (free ? "spectator" : "creative"));
            mc.options.hideGui = free;
        }, ms);
    }

    private void stand(List<FilmStep> s, String name, double x, double z, double tx, double ty, double tz, int ms) {
        faire(s, name, mc -> aim(mc, abs(x, 1.62, z), abs(tx, ty, tz)), ms);
    }

    private void openHub(List<FilmStep> s, String name) {
        view(s, "Devant le Hub", false, 500);
        stand(s, "Devant le Hub, posé", TURN + .5, END + 4.2, TURN + .5, .6, END + 1.5, 700);
        souple(s, name, mc -> useBlock(mc, at(TURN, 0, END + 1)), FilmActions::painted, 15_000, 2500);
    }

    private static void key(KeyMapping k) {
        KeyMapping.click(k.getKey());
    }

    @Override
    public List<FilmStep> steps() {
        List<FilmStep> s = new ArrayList<>();
        faire(s, "Écran titre", MenusScenario::lockWindow, 3000);
        faire(s, "Un monde solo neuf", MenusScenario::create, 2000);
        for (int i = 0; i < 6; i++) {
            souple(s, "Création du monde", mc -> {}, mc -> mc.level != null && mc.player != null && MenusScenario.anchor(mc) != null, 80_000, 500, FilmActions::screenName);
        }
        faire(s, "Entrée dans le monde", mc -> {}, 12_000);
        souple(s, "Page d'accueil refermée", mc -> {
            if (mc.screen != null) {
                keyOnScreen(mc, 256);
            }
        }, mc -> mc.screen == null, 10_000, 1000);
        faire(s, "Mise en place", mc -> {
            BlockPos a = MenusScenario.anchor(mc);
            base = new BlockPos(a.getX() + 600, 180, a.getZ() + 600);
            server(mc, (l, p) -> FilmWorld.calme(p, 5000));
            cmd(mc, "gamemode spectator");
            FilmActions.tpLook(mc, base.getX() + 7, base.getY() + 3, base.getZ() + 10, 180, 10);
            mc.options.hideGui = true;
        }, 8000);
        faire(s, "Le hall", mc -> server(mc, (l, p) -> hall(l)), 4000);
        faire(s, "Les blocs", mc -> server(mc, this::warehouse), 6000);

        move(s, "Vue d'ensemble", 7000, k -> abs(17 - 8 * k, 5.4 - 1.4 * k, 12.5 - .8 * k), k -> abs(8 - 1.5 * k, 2.2, 2));
        photo(s, "ensemble");
        move(s, "Le Garage", 4500, k -> abs(4.6 - .8 * k, 2 - .7 * k, 6.2 - .6 * k), k -> abs(.8, .6, 2.5));
        photo(s, "garage");
        move(s, "Les racks de près", 5000, k -> abs(6 + 4 * k, 2.6 + .6 * k, 4.4), k -> abs(6.6 + 4 * k, 2.5 + .6 * k, 1.8));
        photo(s, "racks");

        faire(s, "Un butin", mc -> server(mc, (l, p) -> {
            p.getInventory().clearContent();
            for (int i = 0; i < 4; i++) {
                p.getInventory().setItem(9 + i, new ItemStack(Items.IRON_INGOT, 64));
            }
            p.getInventory().setItem(14, new ItemStack(Items.TORCH, 48));
        }), 500);
        openHub(s, "Le Hub");
        photo(s, "hub");
        faire(s, "Le butin au dépôt", mc -> {
            quickMove(mc, "minecraft:iron_ingot");
            quickMove(mc, "minecraft:torch");
        }, 1500);
        photo(s, "depot");
        faire(s, "Écran refermé", mc -> mc.player.closeContainer(), 100);
        view(s, "Caméra libre", true, 100);
        follow(s, "Il vient chercher et range", -2.2, 1.7, 6.4, this::idle);
        photo(s, "range");

        openHub(s, "Le Hub, stock à jour");
        faire(s, "Recherche", mc -> page(mc, "var q=document.getElementById('search');q.value='diam';q.dispatchEvent(new Event('input'));"), 1200);
        faire(s, "Un type choisi", mc -> page(mc, "[].filter.call(document.querySelectorAll('.cell'),function(c){return c.style.display!=='none'})[0].click();"), 1400);
        photo(s, "choix");
        faire(s, "Demande", mc -> page(mc, "[].slice.call(document.querySelectorAll('#ask .kit-btn')).pop().click();"), 1800);
        photo(s, "demande");
        faire(s, "Écran refermé", mc -> mc.player.closeContainer(), 100);
        view(s, "Caméra libre", true, 100);
        for (int i = 1; i <= 3; i++) {
            int limit = i;
            long[] from = new long[1];
            follow(s, "Il va le prendre " + i, -2.2, 1.7, 5.8, mc -> {
                if (from[0] == 0) {
                    from[0] = System.nanoTime();
                }
                return limit < 3 && System.nanoTime() - from[0] > 1.5e9 || idle(mc);
            });
            photo(s, "livre-" + i);
        }
        openHub(s, "C'est arrivé");
        photo(s, "retrait");
        faire(s, "Récupéré", mc -> quickMove(mc, "minecraft:diamond"), 1200);
        faire(s, "Écran refermé", mc -> mc.player.closeContainer(), 200);

        stand(s, "Devant un rack", 7.5, 4.6, 7.25, 1.75, 2, 1500);
        photo(s, "facade");
        for (int i = 0; i < 3; i++) {
            faire(s, "À la main", mc -> key(mc.options.keyAttack), 600);
        }
        photo(s, "main");
        faire(s, "Un câble coupé", mc -> server(mc, (l, p) -> {
            set(l, 0, 0, 1, Blocks.AIR.defaultBlockState());
        }), 2500);
        photo(s, "sans-donnees");
        faire(s, "Câble reposé", mc -> server(mc, (l, p) -> {
            set(l, 0, 0, 1, WarehouseContent.CABLE.get().defaultBlockState());
            l.setBlock(at(0, 0, 1), Block.updateFromNeighbourShapes(l.getBlockState(at(0, 0, 1)), l, at(0, 0, 1)), Block.UPDATE_ALL);
        }), 500);
        view(s, "Caméra libre", true, 300);
        faire(s, "Dernière demande", mc -> server(mc, (l, p) -> WarehouseService.get(p.server).ask(p, (fr.eriniumgroup.skyzer.warehouse.hub.HubBlockEntity) l.getBlockEntity(at(TURN, 0, END + 1)),
                ItemKey.of(new ItemStack(Items.DIAMOND)), 64)), 500);
        move(s, "Au travail", 12_000, k -> abs(-2 + 13 * k, 6.6 - 1.6 * k, 12), k -> abs(6 + 3 * k, 1.8, 2.4));
        photo(s, "fin");
        return s;
    }
}
