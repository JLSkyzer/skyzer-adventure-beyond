package fr.eriniumgroup.skyzer.dev;

import org.apache.logging.log4j.LogManager;
import fr.eriniumgroup.skyzer.client.warehouse.ClientPorters;
import fr.eriniumgroup.skyzer.client.warehouse.RackMeshes;
import fr.eriniumgroup.skyzer.client.web.mcef.McefWebView;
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
class WarehouseScenario implements FilmScenario {

    private static final int HIGH = 5, FIRST = 2, LAST = 12, TURN = 14, LINE = 2, END = 5;
    private static final String[] STOCK = {"minecraft:cobblestone", "minecraft:oak_log", "minecraft:oak_planks", "minecraft:coal", "minecraft:redstone", "minecraft:copper_ingot",
            "minecraft:lapis_lazuli", "minecraft:glass", "minecraft:bread", "minecraft:quartz", "minecraft:emerald", "minecraft:slime_ball", "minecraft:ender_pearl", "minecraft:bone",
            "minecraft:string", "minecraft:leather", "minecraft:sugar_cane", "minecraft:sand", "minecraft:gravel", "minecraft:amethyst_shard", "minecraft:blaze_rod", "minecraft:carrot",
            "minecraft:brick", "minecraft:obsidian", "minecraft:glowstone_dust", "minecraft:gunpowder", "minecraft:iron_block", "minecraft:gold_ingot", "create:brass_ingot", "create:andesite_alloy",
            "create:cogwheel", "create:electron_tube", "botania:manasteel_ingot", "ad_astra:steel_ingot", "ae2:certus_quartz_crystal", "minecraft:paper", "minecraft:book", "minecraft:arrow",
            "minecraft:apple", "minecraft:honeycomb", "minecraft:clay_ball", "minecraft:wheat"};

    protected volatile BlockPos base;
    private int number;
    private Vec3 eye, look;
    private long last;

    /** {@code entrepot} : le film ; {@code -racks} : racks cachés à tort par le pack ; {@code -fps} : ce que coûte leur dessin. */
    private final String id;

    WarehouseScenario(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public boolean titre() {
        return true;
    }

    @Override
    public boolean login() {
        return true;
    }

    @Override
    public boolean parkedMouse() {
        return true;
    }

    @Override
    public boolean toasts() {
        return true;
    }

    protected final void photo(List<FilmStep> s, String name) {
        MenusScenario.photo(s, "film-" + id(), ++number, name);
    }

    // --- décor ---

    protected final BlockPos at(int x, int y, int z) {
        return base.offset(x, y, z);
    }

    protected final void set(ServerLevel l, int x, int y, int z, BlockState st) {
        l.setBlock(at(x, y, z), st, Block.UPDATE_ALL);
    }

    protected static BlockState facing(Block b, Direction d) {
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
                set(l, x, 8, z, (beam ? Blocks.STRIPPED_DARK_OAK_LOG : Math.floorMod(x, 5) >= 3 && Math.floorMod(z, 4) <= 1 ? Blocks.SEA_LANTERN : Blocks.DARK_OAK_PLANKS).defaultBlockState());
            }
        }
    }

    private void warehouse(ServerLevel l, ServerPlayer p) {
        for (int x = FIRST; x <= LAST; x++) {
            for (int y = 0; y < HIGH; y++) {
                set(l, x, y, LINE - 1, facing(WarehouseContent.rack(RackTier.BASE), Direction.SOUTH));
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

    /** Ce qui a cassé côté serveur : l'étape suivante fait échouer le film au lieu de filmer un décor en panne. */
    private static volatile RuntimeException broken;

    protected final void server(Minecraft mc, java.util.function.BiConsumer<ServerLevel, ServerPlayer> r) {
        var srv = mc.getSingleplayerServer();
        if (broken != null) {
            throw new IllegalStateException("étape précédente : " + broken.getMessage(), broken);
        }
        srv.execute(() -> {
            try {
                r.accept(srv.overworld(), srv.getPlayerList().getPlayers().get(0));
            } catch (RuntimeException ex) {
                broken = ex;
                throw ex;
            }
        });
    }

    // --- caméra ---

    protected final void aim(Minecraft mc, Vec3 e, Vec3 to) {
        Vec3 d = to.subtract(e);
        mc.player.getAbilities().flying = true;
        mc.player.setDeltaMovement(Vec3.ZERO);
        mc.player.absMoveTo(e.x, e.y - mc.player.getEyeHeight(), e.z, FilmKit.lacet(d.x, d.z), FilmKit.tangage(d.x, d.y, d.z));
    }

    protected final Vec3 abs(double x, double y, double z) {
        return new Vec3(base.getX() + x, base.getY() + y, base.getZ() + z);
    }

    /** Travelling d'un point à un autre, départ et arrivée en douceur. */
    protected final void move(List<FilmStep> s, String name, int ms, DoubleFunction<Vec3> e, DoubleFunction<Vec3> to) {
        long[] start = new long[1];
        s.add(FilmStep.of(name, mc -> start[0] = System.nanoTime()).until(mc -> {
            double t = Mth.clamp((System.nanoTime() - start[0]) / 1e6 / ms, 0, 1), k = t * t * (3 - 2 * t);
            aim(mc, e.apply(k), to.apply(k));
            return t >= 1;
        }).hold(0));
    }

    /** Suit un robot chargé jusqu'à ce que {@code done} soit vrai, 60 s au plus ; il le garde tant qu'il porte quelque chose. */
    protected final void follow(List<FilmStep> s, String name, double dx, double dy, double dz, Predicate<Minecraft> done) {
        java.util.UUID[] kept = {null};
        follow(s, name, dx, dy, dz, () -> {
            var all = ClientPorters.tracks().values();
            if (all.stream().noneMatch(t -> t.id().equals(kept[0]) && !t.cargo().isEmpty())) {
                all.stream().filter(t -> !t.cargo().isEmpty()).findFirst().ifPresent(t -> kept[0] = t.id());
            }
            return all.stream().filter(t -> t.id().equals(kept[0])).findFirst().orElseGet(() -> all.stream().findFirst().orElse(null));
        }, true, done);
    }

    /** @param line suit le couloir : la caméra ne s'écarte que d'une part du chemin parcouru en profondeur */
    protected final void follow(List<FilmStep> s, String name, double dx, double dy, double dz, java.util.function.Supplier<fr.eriniumgroup.skyzer.warehouse.net.S2CPorters.Track> who, boolean line,
                                Predicate<Minecraft> done) {
        long[] start = new long[1];
        s.add(FilmStep.of(name, mc -> {
            start[0] = last = System.nanoTime();
            eye = null;
        }).until(mc -> {
            var track = who.get();
            long now = System.nanoTime();
            if (track != null) {
                Pose p = track.motion().at(ClientPorters.now(mc.level, mc.getFrameTime()));
                Vec3 to = new Vec3(p.x(), p.y() + .7 + p.mast() * .85, p.z()), e = new Vec3(p.x() + dx, p.y() + dy + p.mast() * .8, line ? base.getZ() + dz + Math.max(0, p.z() - base.getZ() - LINE - .5) * .9 : p.z() + dz);
                double k = eye == null ? 1 : 1 - Math.exp(-(now - last) / 1e9 * 3.2);
                eye = eye == null ? e : eye.lerp(e, k);
                look = look == null || k == 1 ? to : look.lerp(to, Math.min(1, k * 1.8));
                aim(mc, eye, look);
            }
            last = now;
            return now - start[0] > 60e9 || now - start[0] > 3e9 && done.test(mc);
        }).hold(0));
    }

    /** Un monde qui refuse le joueur fait échouer le film tout de suite. */
    static boolean accepted(Minecraft mc) {
        if (mc.screen instanceof net.minecraft.client.gui.screens.DisconnectedScreen) {
            throw new IllegalStateException("joueur refusé : " + mc.screen.getTitle().getString());
        }
        return true;
    }

    protected final boolean idle(Minecraft mc) {
        return WarehouseService.get(mc.getSingleplayerServer()).porters().stream().allMatch(p -> p.trip == null && p.cargo.isEmpty());
    }

    protected final void view(List<FilmStep> s, String name, boolean free, int ms) {
        faire(s, name, mc -> {
            cmd(mc, "gamemode " + (free ? "spectator" : "creative"));
            mc.options.hideGui = free;
            mc.options.gamma().set(1.0);
            mc.options.fov().set(free ? 55 : 70);
        }, ms);
    }

    protected final void stand(List<FilmStep> s, String name, double x, double z, double tx, double ty, double tz, int ms) {
        faire(s, name, mc -> aim(mc, abs(x, 1.62, z), abs(tx, ty, tz)), ms);
    }

    private void openHub(List<FilmStep> s, String name) {
        view(s, "Devant le Hub", false, 500);
        stand(s, "Devant le Hub, posé", TURN + .5, END + 4.2, TURN + .5, .6, END + 1.5, 700);
        souple(s, name, mc -> useBlock(mc, at(TURN, 0, END + 1)), FilmActions::painted, 15_000, 2500);
    }

    // --- communs aux films de l'Entrepôt ---

    protected final void rail(ServerLevel l, int x, int z) {
        set(l, x, 0, z, WarehouseContent.RAIL.get().defaultBlockState().setValue(RailBlock.CABLE, true));
    }

    protected final void put(ServerLevel l, BlockPos p, BlockState s) {
        set(l, p.getX(), p.getY(), p.getZ(), s);
    }

    @SuppressWarnings("unchecked")
    protected final <T> T tile(ServerLevel l, BlockPos p) {
        return (T) l.getBlockEntity(at(p.getX(), p.getY(), p.getZ()));
    }

    protected static ItemKey key(String id) {
        return ItemKey.of(new ItemStack(FilmActions.item(id)));
    }

    protected final void hold(List<FilmStep> s, String name, Item item, int n, int ms) {
        faire(s, name, mc -> server(mc, (l, p) -> p.getInventory().setItem(p.getInventory().selected, new ItemStack(item, n))), ms);
    }

    protected final void use(List<FilmStep> s, String name, int x, int y, int z, int ms) {
        faire(s, name, mc -> useBlock(mc, at(x, y, z)), ms);
    }

    /** Attend, caméra posée, que le monde soit comme on veut ; au-delà de {@code seconds}, le film échoue ou continue. */
    protected final void until(List<FilmStep> s, String name, int seconds, boolean must, Predicate<Minecraft> done) {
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

    /** Images par seconde au même endroit, avec et sans la façade des racks, sans la caméra du film sauf au dernier relevé. */
    private void fps(List<FilmStep> s) {
        faire(s, "Réglages du pack", mc -> {
            mc.options.renderDistance().set(10);
            FilmRunner.couper(true);
        }, 6000);
        for (String where : new String[] {"près", "loin"}) {
            boolean near = where.equals("près");
            for (boolean free : new boolean[] {false, true}) {
                for (boolean racks : new boolean[] {true, false, true, false}) {
                    view(s, "Vue", free, 100);
                    faire(s, "Façades", mc -> facades(mc, racks), 100);
                    stand(s, "Face au mur", 7.5, near ? 7 : 13.2, 7.5, near ? 2.5 : 2, 1.5, 1500);
                    count(s, where + (free ? ", F1" : ", interface") + (racks ? ", avec racks" : ", sans racks"));
                }
            }
            faire(s, "Façades", mc -> facades(mc, true), 500);
            photo(s, "fps-" + (near ? "pres" : "loin"));
        }
        view(s, "Vue", false, 100);
        stand(s, "Face au mur", 7.5, 7, 7.5, 2.5, 1.5, 1500);
        faire(s, "Caméra du film", mc -> FilmRunner.couper(false), 500);
        count(s, "près, interface, avec racks, film en cours");
        faire(s, "Caméra coupée", mc -> FilmRunner.couper(true), 500);
        for (int far : new int[] {10, 16}) {
            faire(s, "Distance " + far, mc -> mc.options.renderDistance().set(far), 8000);
            stand(s, "Devant le Hub", TURN + .5, END + 4.2, TURN + .5, .6, END + 1.5, 1500);
            count(s, "devant le Hub fermé, distance " + far);
            faire(s, "Un coffre", mc -> server(mc, (l, p) -> set(l, TURN + 2, 0, END + 2, Blocks.CHEST.defaultBlockState())), 500);
            souple(s, "Coffre ouvert", mc -> useBlock(mc, at(TURN + 2, 0, END + 2)), mc -> mc.screen != null, 15_000, 1500);
            count(s, "coffre ordinaire ouvert, distance " + far);
            faire(s, "Coffre refermé", mc -> mc.player.closeContainer(), 500);
            openHub(s, "Le Hub");
            count(s, "Hub ouvert, distance " + far);
            faire(s, "Caméra du film", mc -> FilmRunner.couper(false), 500);
            count(s, "Hub ouvert, distance " + far + ", film en cours");
            faire(s, "Écran refermé", mc -> {
                FilmRunner.couper(true);
                mc.player.closeContainer();
            }, 500);
        }
    }

    private void count(List<FilmStep> s, String what) {
        long[] t = new long[3];
        s.add(FilmStep.of("Mesure " + what, mc -> {
            t[0] = System.nanoTime();
            t[1] = 0;
            t[2] = McefWebView.paints();
        }).until(mc -> {
            t[1]++;
            double sec = (System.nanoTime() - t[0]) / 1e9;
            if (sec < 6) {
                return false;
            }
            org.apache.logging.log4j.LogManager.getLogger("skyzer-film").info("[film] fps {} : {}", what, String.format(java.util.Locale.ROOT, "%.0f (%.2f ms), %.1f peintures de page/s", t[1] / sec, sec * 1000 / t[1], (McefWebView.paints() - t[2]) / sec));
            return true;
        }).hold(0));
    }

    /** Retire ou remet nos façades : le reste de la scène ne change pas. */
    private void facades(Minecraft mc, boolean on) {
        RackMeshes.clear();
        for (BlockPos q : BlockPos.betweenClosed(at(FIRST, 0, LINE - 1), at(LAST, HIGH, LINE - 1))) {
            if (on && mc.level.getBlockEntity(q) instanceof RackBlockEntity be) {
                RackMeshes.touch(be);
            }
        }
    }

    private void probe(List<FilmStep> s) {
        for (String mode : new String[] {"tous", "sans EntityCulling", "sans Brute Force", "tous, encore"}) {
            faire(s, "Mode " + mode, mc -> {
                try {
                    Class<?> ec = Class.forName("dev.tr7zw.entityculling.EntityCullingModBase");
                    Object task = ec.getField("cullTask").get(ec.getField("instance").get(null));
                    task.getClass().getField("disableBlockEntityCulling").setBoolean(task, mode.equals("sans EntityCulling"));
                    Class.forName("rogo.renderingculling.api.Config").getMethod("setCullBlockEntity", boolean.class).invoke(null, !mode.equals("sans Brute Force"));
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }, 1500);
            for (int i = 0; i < 6; i++) {
                double x = new double[] {7.5, 7.5, 8.2, 6.2, 10.5, 4.5}[i], z = i < 4 ? 4.6 : 5.2;
                view(s, "Ailleurs", false, 100);
                stand(s, "Dos tourné", x, 6.6, x, 1.7, 12, 700);
                stand(s, mode + " x=" + x, x, z, x - .25, 1.75, 2, 100);
                for (int k = 0; k < 4; k++) {
                    faire(s, "Relevé", mc -> hidden(mc, mode + " x=" + x), 700);
                }
                photo(s, mode.replace(' ', '-') + "-" + i);
            }
        }
    }

    /** Racks et coffres devant la caméra, par chunk : combien chaque mod en cache. */
    private void hidden(Minecraft mc, String where) {
        try {
            var skip = Class.forName("rogo.renderingculling.api.CullingStateManager").getMethod("shouldSkipBlockEntity",
                    net.minecraft.world.level.block.entity.BlockEntity.class, net.minecraft.world.phys.AABB.class, BlockPos.class);
            var cullable = Class.forName("dev.tr7zw.entityculling.access.Cullable");
            var n = new java.util.TreeMap<String, int[]>();
            for (BlockPos q : BlockPos.betweenClosed(at(FIRST, 0, LINE - 1), at(LAST, HIGH, LINE + 1))) {
                var be = mc.level.getBlockEntity(q);
                if (!(be instanceof RackBlockEntity) && !(be instanceof net.minecraft.world.level.block.entity.ChestBlockEntity)) {
                    continue;
                }
                int[] c = n.computeIfAbsent((be instanceof RackBlockEntity ? "rack" : "coffre") + " chunk " + (q.getX() >> 4), k -> new int[4]);
                c[0]++;
                c[1] += (boolean) cullable.getMethod("isCulled").invoke(be) ? 1 : 0;
                c[2] += (boolean) cullable.getMethod("isOutOfCamera").invoke(be) ? 1 : 0;
                c[3] += (boolean) skip.invoke(null, be, new net.minecraft.world.phys.AABB(be.getBlockPos()), be.getBlockPos()) ? 1 : 0;
            }
            var t = new StringBuilder();
            n.forEach((k, c) -> t.append(" | ").append(k).append(" : ").append(c[0]).append(", EC ").append(c[1]).append(" (hors champ ").append(c[2]).append("), BF ").append(c[3]));
            org.apache.logging.log4j.LogManager.getLogger("skyzer-film").info("[film] caché {}{}", where, t);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static net.minecraft.client.gui.components.OptionsList options(Minecraft mc) {
        return mc.screen.children().stream().filter(net.minecraft.client.gui.components.OptionsList.class::isInstance)
                .map(net.minecraft.client.gui.components.OptionsList.class::cast).findFirst().orElseThrow();
    }

    /** Clique dans le curseur à cette part de sa largeur, comme une souris. */
    private static void slide(Minecraft mc, String key, double part) {
        String name = net.minecraft.client.resources.language.I18n.get(key);
        for (net.minecraft.client.gui.components.events.ContainerEventHandler row : new ArrayList<net.minecraft.client.gui.components.events.ContainerEventHandler>(options(mc).children())) {
            for (var w : row.children()) {
                if (w instanceof net.minecraft.client.gui.components.AbstractSliderButton b && b.getMessage().getString().startsWith(name)) {
                    double x = b.getX() + 4 + part * (b.getWidth() - 8);
                    mc.screen.mouseClicked(x, b.getY() + 10, 0);
                    mc.screen.mouseReleased(x, b.getY() + 10, 0);
                    return;
                }
            }
        }
        throw new IllegalStateException("curseur absent : " + name);
    }

    protected static void key(KeyMapping k) {
        KeyMapping.click(k.getKey());
    }

    @Override
    public List<FilmStep> steps() {
        List<FilmStep> s = world();
        story(s);
        return s;
    }

    /** Un monde solo neuf, sans foule, et la caméra au-dessus d'un coin de ciel vide. */
    private List<FilmStep> world() {
        List<FilmStep> s = new ArrayList<>();
        faire(s, "Écran titre", MenusScenario::lockWindow, 3000);
        faire(s, "Un monde solo neuf", MenusScenario::create, 2000);
        for (int i = 0; i < 6; i++) {
            souple(s, "Création du monde", WarehouseScenario::accepted, mc -> accepted(mc) && mc.level != null && mc.player != null && MenusScenario.anchor(mc) != null, 80_000, 500, FilmActions::screenName);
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
            // obtenus hors champ : le pack les fête par des particules devant la caméra
            cmd(mc, "advancement grant @s only minecraft:story/smelt_iron");
            cmd(mc, "advancement grant @s only minecraft:story/mine_diamond");
            cmd(mc, "gamemode spectator");
            mc.options.gamma().set(1.0);
            FilmActions.tpLook(mc, base.getX() + 7, base.getY() + 3, base.getZ() + 10, 180, 10);
            mc.options.hideGui = true;
        }, 8000);
        return s;
    }

    protected void story(List<FilmStep> s) {
        faire(s, "Le hall", mc -> server(mc, (l, p) -> hall(l)), 4000);
        faire(s, "Les blocs", mc -> server(mc, this::warehouse), 6000);
        if (id.equals("entrepot-racks")) {
            probe(s);
            return;
        }
        if (id.equals("entrepot-fps")) {
            fps(s);
            fps(s);
            return;
        }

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
        follow(s, "Il vient chercher et range", -1.3, .95, 3.7, this::idle);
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
            follow(s, "Il va le prendre " + i, i == 2 ? 1.6 : -1.4, .9, 3.4, mc -> {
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

        faire(s, "Garage à plat", mc -> server(mc, (l, p) -> {
            ((GarageBlockEntity) l.getBlockEntity(at(0, 0, LINE))).setEnergy(0);
            WarehouseService.get(p.server).ask(p, (fr.eriniumgroup.skyzer.warehouse.hub.HubBlockEntity) l.getBlockEntity(at(TURN, 0, END + 1)), ItemKey.of(new ItemStack(Items.IRON_INGOT)), 32);
        }), 200);
        view(s, "Près du Garage", true, 100);
        move(s, "Au ralenti", 7000, k -> abs(3.6 + 3 * k, 1.4, 5.4), k -> abs(1.2 + 4 * k, .7, 2.5));
        photo(s, "ralenti");
        faire(s, "Musique et sons", mc -> {
            mc.options.hideGui = false;
            mc.setScreen(new net.minecraft.client.gui.screens.SoundOptionsScreen(null, mc.options));
        }, 1200);
        faire(s, "Les curseurs", mc -> options(mc).setScrollAmount(options(mc).getMaxScroll()), 1500);
        photo(s, "curseurs");
        faire(s, "Entrepôt à 25 %", mc -> slide(mc, "skyzer_beyond.warehouse.option.robots", 0.25), 1500);
        photo(s, "curseurs-25");
        faire(s, "Entrepôt coupé", mc -> slide(mc, "skyzer_beyond.warehouse.option.robots", 0), 1200);
        photo(s, "curseurs-0");
        faire(s, "Options refermées", mc -> keyOnScreen(mc, 256), 3000);
        faire(s, "Volume lu dans le fichier", mc -> org.apache.logging.log4j.LogManager.getLogger("skyzer-film").info("[film] volume des robots : {}, des alertes : {}",
                fr.eriniumgroup.skyzer.warehouse.WarehouseClientConfig.ROBOTS.get(), fr.eriniumgroup.skyzer.warehouse.WarehouseClientConfig.ALERTS.get()), 2000);
        faire(s, "Volume rendu", mc -> {
            fr.eriniumgroup.skyzer.warehouse.WarehouseClientConfig.ROBOTS.set(1.0);
            mc.options.hideGui = true;
        }, 300);
        follow(s, "La livraison finit quand même", -1.4, .9, 3.4, this::idle);
    }
}
