package fr.eriniumgroup.skyzer.schem.terrain;

import fr.eriniumgroup.skyzer.schem.SchemFile;
import fr.eriniumgroup.skyzer.schem.SchemTransform;
import fr.eriniumgroup.skyzer.schem.TerrainMode;
import fr.eriniumgroup.skyzer.schem.terrain.TerrainShaper.FillLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * Terrassement préalable d'une pose précise, colonne par colonne et réparti sur plusieurs pas : comblement sous l'emprise (pierre,
 * puis sous-surface et surface du biome), dégagement au-dessus, couronne de raccord, arbres touchés retirés.
 */
public final class TerrainApplier {

    public static final int RING_WIDTH = 24;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int MAX_FILL_DEPTH = 96, CAVITY_DEPTH = 16, TREE_CAP = 2000;

    private final ServerLevel level;
    private final TerrainMode mode;
    private final int minX, minZ, w, l;
    private final boolean[][] footprint;
    private final int[][] ground, surfTop, schemBottom;
    private final RingPlan ring;
    private final int schemTopY;
    private int next;

    public static int solIndexY(SchemFile f) {
        return f.metadata() == null ? 0 : f.metadata().getInt("SkyzerSolY");
    }

    public TerrainApplier(ServerLevel level, SchemFile file, BlockPos origin, Rotation rot, Mirror mir, TerrainMode mode) {
        this.level = level;
        this.mode = mode;
        int solY = solIndexY(file);
        boolean[][] fp = TerrainShaper.footprint(file, solY);
        BlockPos o = file.offset();
        int loX = Integer.MAX_VALUE, loZ = Integer.MAX_VALUE, hiX = Integer.MIN_VALUE, hiZ = Integer.MIN_VALUE;
        for (int x = 0; x < file.width(); x++) {
            for (int z = 0; z < file.length(); z++) {
                if (fp[x][z]) {
                    BlockPos p = origin.offset(SchemTransform.apply(new BlockPos(o.getX() + x, 0, o.getZ() + z), rot, mir));
                    loX = Math.min(loX, p.getX());
                    hiX = Math.max(hiX, p.getX());
                    loZ = Math.min(loZ, p.getZ());
                    hiZ = Math.max(hiZ, p.getZ());
                }
            }
        }
        int margin = mode == TerrainMode.BEARD || mode == TerrainMode.ENCAPSULATED ? RING_WIDTH + 1 : 0;
        if (loX > hiX) {   // aucune colonne d'emprise
            loX = hiX = origin.getX();
            loZ = hiZ = origin.getZ();
        }
        minX = loX - margin;
        minZ = loZ - margin;
        w = hiX - loX + 1 + 2 * margin;
        l = hiZ - loZ + 1 + 2 * margin;
        footprint = new boolean[w][l];
        ground = new int[w][l];
        surfTop = new int[w][l];
        schemBottom = new int[w][l];
        int baseY = origin.getY() + o.getY() + solY;
        schemTopY = origin.getY() + o.getY() + file.height() - 1;
        for (int x = 0; x < file.width(); x++) {
            for (int z = 0; z < file.length(); z++) {
                if (!fp[x][z]) {
                    continue;
                }
                BlockPos p = origin.offset(SchemTransform.apply(new BlockPos(o.getX() + x, 0, o.getZ() + z), rot, mir));
                int lx = p.getX() - minX, lz = p.getZ() - minZ;
                footprint[lx][lz] = true;
                int yMin = 0;
                while (yMin < file.height() && file.palette().get(file.paletteIndexAt(x, yMin, z)).equals("minecraft:structure_void")) {
                    yMin++;
                }
                schemBottom[lx][lz] = origin.getY() + o.getY() + yMin;
            }
        }
        for (int lx = 0; lx < w; lx++) {
            for (int lz = 0; lz < l; lz++) {
                int wx = minX + lx, wz = minZ + lz;
                surfTop[lx][lz] = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz) - 1;
                ground[lx][lz] = groundY(wx, wz);
            }
        }
        if (margin > 0) {
            ring = TerrainShaper.planRing(new HeightGrid(minX, minZ, ground), footprint, baseY, RING_WIDTH);
        } else {
            ring = null;
        }
    }

    private static boolean solidGround(BlockState s) {
        return s.blocksMotion() && !s.is(BlockTags.LOGS) && !s.is(BlockTags.LEAVES);
    }

    private int groundY(int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y, z);
        while (y > level.getMinBuildHeight() && !solidGround(level.getBlockState(p.setY(y)))) {
            y--;
        }
        return y;
    }

    public int columns() {
        return w * l;
    }

    /** Traite des colonnes jusqu'à l'échéance ; vrai quand tout est fait. */
    public boolean step(long deadlineNanos) {
        int total = w * l;
        while (next < total) {
            int lx = next / l, lz = next % l;
            next++;
            if (mode == TerrainMode.NONE) {
                continue;
            }
            if (footprint[lx][lz]) {
                footprintColumn(lx, lz);
            } else if (ring != null && ring.inRing(lx, lz)) {
                ringColumn(lx, lz);
            }
            if ((next & 15) == 0 && System.nanoTime() > deadlineNanos) {
                return false;
            }
        }
        return true;
    }

    private BlockState surfaceState(int lx, int lz) {
        BlockState s = level.getBlockState(new BlockPos(minX + lx, ground[lx][lz], minZ + lz));
        return s.isAir() || !s.getFluidState().isEmpty() ? Blocks.GRASS_BLOCK.defaultBlockState() : s;
    }

    private BlockState subState(int lx, int lz) {
        BlockState s = level.getBlockState(new BlockPos(minX + lx, ground[lx][lz] - 1, minZ + lz));
        return s.isAir() || !s.getFluidState().isEmpty() ? Blocks.DIRT.defaultBlockState() : s;
    }

    private void fill(int lx, int lz, int g, int top) {
        int from = Math.max(g, top - MAX_FILL_DEPTH);
        BlockState surface = surfaceState(lx, lz), sub = subState(lx, lz);
        for (FillLayer fl : TerrainShaper.fillLayers(from, top, 1, 3)) {
            BlockState s = switch (fl.kind()) {
                case STONE -> Blocks.STONE.defaultBlockState();
                case SUBSURFACE -> sub;
                case SURFACE -> surface;
            };
            for (int y = fl.fromY(); y <= fl.toY(); y++) {
                level.setBlock(new BlockPos(minX + lx, y, minZ + lz), s, FLAGS);
            }
        }
    }

    private void footprintColumn(int lx, int lz) {
        int g = ground[lx][lz];
        int fillTop = schemBottom[lx][lz] - 1;
        if (fillTop > g) {
            fill(lx, lz, g, fillTop);
        }
        int y0 = Math.min(g, fillTop);
        for (int y = y0; y >= fillTop - CAVITY_DEPTH && y > level.getMinBuildHeight(); y--) {   // cavités sous les fondations
            BlockPos p = new BlockPos(minX + lx, y, minZ + lz);
            if (!solidGround(level.getBlockState(p))) {
                level.setBlock(p, Blocks.STONE.defaultBlockState(), FLAGS);
            }
        }
        if (mode != TerrainMode.BURIED) {
            clearAbove(lx, lz, schemTopY);
        }
    }

    private void ringColumn(int lx, int lz) {
        int g = ground[lx][lz], t = ring.target(lx, lz);
        if (t > g) {
            fill(lx, lz, g, t);
            clearAbove(lx, lz, t);
        } else if (t < g) {
            BlockState surface = surfaceState(lx, lz);
            clearAbove(lx, lz, t);
            level.setBlock(new BlockPos(minX + lx, t, minZ + lz), surface, FLAGS);
        }
    }

    /** Retire tout ce qui dépasse {@code keepTop} jusqu'à l'ancienne surface, et les arbres touchés en entier. */
    private void clearAbove(int lx, int lz, int keepTop) {
        for (int y = keepTop + 1; y <= surfTop[lx][lz]; y++) {
            BlockPos p = new BlockPos(minX + lx, y, minZ + lz);
            BlockState s = level.getBlockState(p);
            if (s.isAir()) {
                continue;
            }
            if (s.is(BlockTags.LOGS)) {
                removeTree(p);
            }
            level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
        }
    }

    private void removeTree(BlockPos start) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        seen.add(start);
        while (!queue.isEmpty() && seen.size() <= TREE_CAP) {
            BlockPos c = queue.poll();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos n = c.offset(dx, dy, dz);
                        if (seen.contains(n)) {
                            continue;
                        }
                        BlockState s = level.getBlockState(n);
                        boolean log = s.is(BlockTags.LOGS);
                        boolean leaf = s.getBlock() instanceof LeavesBlock && !s.getValue(LeavesBlock.PERSISTENT);
                        if (log || leaf) {
                            seen.add(n);
                            queue.add(n);
                        }
                    }
                }
            }
        }
        for (BlockPos p : seen) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
        }
    }
}
