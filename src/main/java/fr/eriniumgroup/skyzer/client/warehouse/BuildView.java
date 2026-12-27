package fr.eriniumgroup.skyzer.client.warehouse;

import com.mojang.blaze3d.platform.InputConstants;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.net.BlockStatus;
import fr.eriniumgroup.skyzer.warehouse.net.CableBlock;
import fr.eriniumgroup.skyzer.warehouse.net.NetBuilder;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlock;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfBlock;
import fr.eriniumgroup.skyzer.warehouse.rail.RailBlock;
import fr.eriniumgroup.skyzer.warehouse.rail.RailMap;
import fr.eriniumgroup.skyzer.warehouse.rail.RailPiece;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Mode construction (S12.2) : rail, câble ou rack en main, une touche montre ce que chaque rail dessert, ce qui manque aux
 * blocs déjà posés, et où poser la suite.
 */
final class BuildView {

    static final KeyMapping KEY = new KeyMapping("key.skyzer_beyond.build_view", InputConstants.Type.KEYSYM, InputConstants.KEY_J, "key.categories.skyzer_beyond");

    private static final int REACH = 20, HIGH = 12, PERIOD = 10, GHOSTS = 40, SEARCH = 6000;
    private static final int SERVED = 0x41C7D8, NO_DATA = 0xE8463C, NO_RAIL = 0xF2A33A, GHOST = 0x7FE0A0;

    private enum Piece { RACK, RAIL, CABLE }

    private static boolean on, told;
    private static int wait;
    private static Piece piece;
    private static List<AABB> served = List.of(), noData = List.of(), noRail = List.of(), ghosts = List.of();

    private BuildView() {}

    static void clear() {
        on = told = false;
        piece = null;
        served = noData = noRail = ghosts = List.of();
    }

    private static Piece held(Minecraft mc) {
        for (var stack : List.of(mc.player.getMainHandItem(), mc.player.getOffhandItem())) {
            if (stack.getItem() instanceof BlockItem i) {
                Block b = i.getBlock();
                if (b instanceof ShelfBlock) {
                    return Piece.RACK;
                }
                if (b instanceof RailPiece) {
                    return Piece.RAIL;
                }
                if (b instanceof CableBlock) {
                    return Piece.CABLE;
                }
            }
        }
        return null;
    }

    static void tick(Minecraft mc) {
        if (mc.player == null) {
            return;
        }
        Piece now = held(mc);
        while (KEY.consumeClick()) {
            if (now != null) {
                on = !on;
                mc.gui.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false); // le rappel de la touche couvrirait la légende
                wait = 0;
            }
        }
        if (now != null && !told && !KEY.isUnbound()) {
            told = true;
            mc.player.displayClientMessage(Texts.tr("warehouse.build.hint", KEY.getTranslatedKeyMessage()), true);
        }
        if (now != piece) {
            piece = now;
            wait = 0;
        }
        if (on && piece != null && --wait <= 0) {
            wait = PERIOD;
            scan(mc.level, mc.player.blockPosition());
        }
    }

    private static void scan(Level level, BlockPos me) {
        List<BlockPos> red = new ArrayList<>(), orange = new ArrayList<>();
        int cx = SectionPos.blockToSectionCoord(me.getX()), cz = SectionPos.blockToSectionCoord(me.getZ()), r = (REACH >> 4) + 1;
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                if (!level.hasChunk(x, z)) {
                    continue;
                }
                for (BlockEntity e : level.getChunk(x, z).getBlockEntities().values()) {
                    if (e instanceof WarehouseBlockEntity be && be.status() != BlockStatus.OK && be.getBlockPos().closerThan(me, REACH * 1.5)) {
                        (be.status() == BlockStatus.NO_DATA ? red : orange).add(be.getBlockPos());
                    }
                }
            }
        }
        Map<BlockPos, Integer> columns = columns(level, me);
        served = merge(columns);
        noData = red.stream().map(p -> new AABB(p).inflate(0.01)).toList();
        noRail = orange.stream().map(p -> new AABB(p).inflate(0.01)).toList();
        Set<BlockPos> next = switch (piece) {
            case RACK -> racks(level, columns);
            case RAIL -> rails(level, orange);
            case CABLE -> cables(level, red.stream().min(Comparator.comparingDouble(p -> p.distSqr(me))).orElse(null));
        };
        ghosts = next.stream().sorted(Comparator.comparingDouble(p -> p.distSqr(me))).limit(GHOSTS).map(p -> new AABB(p).deflate(0.12)).toList();
    }

    /** Colonnes desservies : le bas de chacune, et sa hauteur en blocs. */
    private static Map<BlockPos, Integer> columns(Level level, BlockPos me) {
        Map<BlockPos, Integer> out = new HashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(me.offset(-REACH, -HIGH, -REACH), me.offset(REACH, HIGH, REACH))) {
            RailMap.Shape s = RailPiece.at(level, p);
            if (s == null || !s.serves()) {
                continue;
            }
            int high = 1;
            while (high <= WarehouseNet.MAX_LEVEL && NetBuilder.free(level, p.above(high))) {
                high++;
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos side = p.relative(d);
                if (RailPiece.at(level, side) == null) {
                    out.merge(side.immutable(), high, Math::max);
                }
            }
        }
        return out;
    }

    /** Une seule boîte pour des colonnes voisines de même hauteur : le long de x, puis le long de z. */
    private static List<AABB> merge(Map<BlockPos, Integer> columns) {
        record Run(int y, int high, int x0, int x1) {}
        Map<Run, List<Integer>> runs = new HashMap<>();
        Set<BlockPos> left = new HashSet<>(columns.keySet());
        for (BlockPos p : new TreeMap<>(columns).keySet()) {
            if (!left.contains(p)) {
                continue;
            }
            int high = columns.get(p), x0 = p.getX(), x1 = x0;
            while (left.contains(p.offset(x0 - 1 - p.getX(), 0, 0)) && columns.get(p.offset(x0 - 1 - p.getX(), 0, 0)) == high) {
                x0--;
            }
            while (left.contains(p.offset(x1 + 1 - p.getX(), 0, 0)) && columns.get(p.offset(x1 + 1 - p.getX(), 0, 0)) == high) {
                x1++;
            }
            for (int x = x0; x <= x1; x++) {
                left.remove(new BlockPos(x, p.getY(), p.getZ()));
            }
            runs.computeIfAbsent(new Run(p.getY(), high, x0, x1), k -> new ArrayList<>()).add(p.getZ());
        }
        List<AABB> out = new ArrayList<>();
        runs.forEach((k, zs) -> {
            zs.sort(null);
            for (int i = 0; i < zs.size(); ) {
                int j = i;
                while (j + 1 < zs.size() && zs.get(j + 1) == zs.get(j) + 1) {
                    j++;
                }
                out.add(new AABB(k.x0, k.y, zs.get(i), k.x1 + 1, k.y + k.high, zs.get(j) + 1).inflate(-0.03));
                i = j + 1;
            }
        });
        return out;
    }

    private static boolean empty(Level level, BlockPos p) {
        return level.getBlockState(p).canBeReplaced();
    }

    /** À portée d'un rail, contre un bloc de rangement déjà là ; au sol devant un rail nu. */
    private static Set<BlockPos> racks(Level level, Map<BlockPos, Integer> columns) {
        Set<BlockPos> out = new HashSet<>();
        columns.forEach((foot, high) -> {
            for (int h = 0; h < high; h++) {
                BlockPos p = foot.above(h);
                boolean beside = h == 0;
                for (Direction d : Direction.values()) {
                    beside |= level.getBlockState(p.relative(d)).getBlock() instanceof ShelfBlock;
                }
                if (beside && empty(level, p)) {
                    out.add(p);
                    break;
                }
            }
        });
        return out;
    }

    /** Au sol, devant la façade des blocs qu'aucun rail ne longe. */
    private static Set<BlockPos> rails(Level level, List<BlockPos> lonely) {
        Set<BlockPos> out = new HashSet<>();
        for (BlockPos b : lonely) {
            BlockState s = level.getBlockState(b);
            if (!s.hasProperty(WarehouseBlock.FACING)) {
                continue;
            }
            BlockPos p = b.relative(s.getValue(WarehouseBlock.FACING));
            for (int i = 0; i <= WarehouseNet.MAX_LEVEL && empty(level, p); i++, p = p.below()) {
                if (Block.canSupportRigidBlock(level, p.below())) {
                    out.add(p);
                    break;
                }
            }
        }
        return out;
    }

    /** Le chemin de câble le plus court entre un bloc isolé et un bloc déjà relié. */
    private static Set<BlockPos> cables(Level level, @javax.annotation.Nullable BlockPos from) {
        Set<BlockPos> out = new HashSet<>();
        if (from == null) {
            return out;
        }
        Map<BlockPos, BlockPos> back = new HashMap<>(Map.of(from, from));
        ArrayDeque<BlockPos> todo = new ArrayDeque<>(List.of(from));
        while (!todo.isEmpty() && back.size() < SEARCH) {
            BlockPos p = todo.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (back.containsKey(n) || !level.isLoaded(n)) {
                    continue;
                }
                if (!n.equals(from) && level.getBlockEntity(n) instanceof WarehouseBlockEntity be && be.status() != BlockStatus.NO_DATA) {
                    for (BlockPos q = p; !q.equals(from); q = back.get(q)) {
                        if (!CableBlock.joins(level, q)) {
                            out.add(q);
                        }
                    }
                    return out;
                }
                if (empty(level, n) || CableBlock.joins(level, n) || level.getBlockState(n).getBlock() instanceof RailBlock) {
                    back.put(n, p);
                    todo.add(n);
                }
            }
        }
        return out;
    }

    private static boolean shown() {
        return on && piece != null;
    }

    static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != GlowBoxes.STAGE || !shown()) {
            return;
        }
        float beat = (float) (0.75 + 0.25 * Math.sin(System.currentTimeMillis() / 260.0));
        GlowBoxes.draw(e, served, new GlowBoxes.Style(SERVED, 0.06F, 0.45F, 1.5F, false));
        GlowBoxes.draw(e, ghosts, new GlowBoxes.Style(GHOST, 0.22F * beat, 0.8F * beat, 2F, false));
        GlowBoxes.draw(e, noRail, new GlowBoxes.Style(NO_RAIL, 0.3F, 0.9F, 2.5F, true));
        GlowBoxes.draw(e, noData, new GlowBoxes.Style(NO_DATA, 0.3F, 0.9F, 2.5F, true));
    }

    /** Légende : une couleur, un ou deux mots. */
    static void legend(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (!shown() || mc.options.hideGui || mc.screen != null) {
            return;
        }
        int[] colors = {SERVED, GHOST, NO_DATA, NO_RAIL};
        String[] keys = {"served", "ghost", "no_data", "no_rail"};
        Component[] words = new Component[4];
        int w = 0;
        for (int i = 0; i < 4; i++) {
            words[i] = Texts.tr("warehouse.build." + keys[i]);
            w += mc.font.width(words[i]) + 22;
        }
        int x = (width - w) / 2, y = height - 74;
        g.fill(x - 4, y - 4, x + w - 4, y + 12, 0xC00B0F1A);
        g.fill(x - 4, y + 12, x + w - 4, y + 13, 0xFFFF7A45);
        for (int i = 0; i < 4; i++) {
            g.fill(x, y, x + 8, y + 8, 0xFF000000 | colors[i]);
            g.drawString(mc.font, words[i], x + 12, y, 0xFFE8EEFC, false);
            x += mc.font.width(words[i]) + 22;
        }
    }
}
