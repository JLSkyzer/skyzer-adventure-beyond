package fr.eriniumgroup.skyzer.schem;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Pose d'un {@code .schem} répartie sur plusieurs pas : blocs (couche par couche, du bas vers le haut), passe de formes des voisins,
 * blocs à données, entités, marqueurs du réglage, marqueurs du fichier.
 */
public final class PlacementTask {

    private enum Phase { TERRAIN, BLOCKS, SHAPES, SHELL, BLOCK_ENTITIES, ENTITIES, SETTING_MARKERS, FILE_MARKERS, DONE }

    private final ServerLevel level;
    private final SchemFile file;
    private final BlockPos origin;
    private final PlaceSettings settings;
    private final SchemPalette palette;
    private final CompletableFuture<Void> future = new CompletableFuture<>();
    private final long total;
    private final int maxBlocksPerStep;

    private Phase phase = Phase.TERRAIN;
    private fr.eriniumgroup.skyzer.schem.terrain.TerrainApplier terrain;
    private long cursor;       // cellule courante pour BLOCKS puis SHAPES
    private int listIndex;     // index dans la liste courante pour les phases à listes

    PlacementTask(ServerLevel level, SchemFile file, BlockPos origin, PlaceSettings settings, int maxBlocksPerStep) {
        this.level = level;
        this.file = file;
        this.origin = origin;
        this.settings = settings;
        this.palette = file.resolvedPalette();
        this.total = (long) file.width() * file.height() * file.length();
        this.maxBlocksPerStep = maxBlocksPerStep;
    }

    private java.util.function.IntConsumer progressListener;
    private int lastDecile;

    /** Appelé à chaque nouveau palier de 10 % (10, 20, … 90) ; jamais pour 100 %. */
    public void onProgress(java.util.function.IntConsumer listener) {
        this.progressListener = listener;
    }

    private void notifyProgress() {
        if (progressListener == null) {
            return;
        }
        int decile = (int) (progress() * 10);
        while (lastDecile < decile && lastDecile < 9) {
            lastDecile++;
            progressListener.accept(lastDecile * 10);
        }
    }

    public boolean done() {
        return phase == Phase.DONE;
    }

    public CompletableFuture<Void> future() {
        return future;
    }

    public double progress() {
        return switch (phase) {
            case TERRAIN -> 0.0;
            case BLOCKS -> 0.5 * cursor / (double) Math.max(1, total);
            case SHAPES -> 0.5 + 0.4 * cursor / (double) Math.max(1, total);
            case DONE -> 1.0;
            default -> 0.95;
        };
    }

    /** Monde → position : décalage du fichier, miroir, rotation, puis ancre. */
    BlockPos worldOf(int x, int y, int z) {
        BlockPos o = file.offset();
        return origin.offset(SchemTransform.apply(new BlockPos(o.getX() + x, o.getY() + y, o.getZ() + z), settings.rotation(), settings.mirror()));
    }

    /** Fait avancer la pose ; {@code nanosBudget <= 0} : sans limite de temps. Vrai quand tout est posé. */
    public boolean step(long nanosBudget) {
        long deadline = nanosBudget > 0 ? System.nanoTime() + nanosBudget : Long.MAX_VALUE;
        int budget = maxBlocksPerStep;
        while (phase != Phase.DONE) {
            switch (phase) {
                case TERRAIN -> terrainStep(deadline);
                case BLOCKS -> budget = placeBlocks(budget, deadline);
                case SHELL -> shell();
                case SHAPES -> budget = updateShapes(budget, deadline);
                case BLOCK_ENTITIES -> blockEntities();
                case ENTITIES -> entities();
                case SETTING_MARKERS -> settingMarkers();
                case FILE_MARKERS -> fileMarkers();
                default -> { }
            }
            if (budget <= 0 || System.nanoTime() > deadline) {
                if (phase == Phase.TERRAIN || phase == Phase.BLOCKS || phase == Phase.SHAPES) {
                    notifyProgress();
                    return false;
                }
            }
        }
        future.complete(null);
        return true;
    }

    public void runToCompletion() {
        while (!step(0)) {
            // la pose sans limite de temps termine en un pas : la boucle protège d'un budget de blocs fini
        }
    }

    private void terrainStep(long deadline) {
        if (settings.terrain() == TerrainMode.NONE) {
            phase = Phase.BLOCKS;
            return;
        }
        if (terrain == null) {
            terrain = new fr.eriniumgroup.skyzer.schem.terrain.TerrainApplier(level, file, origin, settings.rotation(), settings.mirror(), settings.terrain());
        }
        if (terrain.step(deadline)) {
            phase = Phase.BLOCKS;
        }
    }

    /** Coque de pierre d'épaisseur 1 sous le sol autour des faces exposées, hors de la boîte du fichier. */
    private void shell() {
        int solY = fr.eriniumgroup.skyzer.schem.terrain.TerrainApplier.solIndexY(file);
        Rotation inv = switch (settings.rotation()) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            default -> settings.rotation();
        };
        BlockPos o = file.offset();
        int base = origin.getY() + o.getY() + solY;
        for (int y = 0; y < Math.min(solY, file.height()); y++) {
            for (int z = 0; z < file.length(); z++) {
                for (int x = 0; x < file.width(); x++) {
                    int idx = file.paletteIndexAt(x, y, z);
                    if (palette.isVoid(idx) || palette.isAir(idx)) {
                        continue;
                    }
                    BlockPos c = worldOf(x, y, z);
                    for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                        BlockPos n = c.relative(d);
                        if (n.getY() >= base || !level.getBlockState(n).isAir()) {
                            continue;
                        }
                        BlockPos rel = SchemTransform.apply(SchemTransform.apply(n.subtract(origin), inv, Mirror.NONE), Rotation.NONE, settings.mirror());
                        boolean inBox = rel.getX() >= o.getX() && rel.getX() < o.getX() + file.width()
                                && rel.getY() >= o.getY() && rel.getY() < o.getY() + file.height()
                                && rel.getZ() >= o.getZ() && rel.getZ() < o.getZ() + file.length();
                        if (!inBox) {
                            level.setBlock(n, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                        }
                    }
                }
            }
        }
        phase = Phase.BLOCK_ENTITIES;
    }

    private int placeBlocks(int budget, long deadline) {
        final int w = file.width(), l = file.length();
        while (cursor < total && budget > 0) {
            int x = (int) (cursor % w), z = (int) (cursor / w % l), y = (int) (cursor / ((long) w * l));
            int idx = file.paletteIndexAt(x, y, z);
            cursor++;
            budget--;
            if (!palette.isVoid(idx)) {
                BlockPos pos = worldOf(x, y, z);
                if (palette.isAir(idx)) {
                    if (!level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    }
                } else {
                    BlockState s = palette.state(idx).mirror(settings.mirror()).rotate(settings.rotation());
                    level.setBlock(pos, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
            if ((cursor & 255) == 0 && System.nanoTime() > deadline) {
                return 0;
            }
        }
        if (cursor >= total) {
            phase = Phase.SHAPES;
            cursor = 0;
        }
        return budget;
    }

    private int updateShapes(int budget, long deadline) {
        final int w = file.width(), l = file.length();
        while (cursor < total && budget > 0) {
            int x = (int) (cursor % w), z = (int) (cursor / w % l), y = (int) (cursor / ((long) w * l));
            int idx = file.paletteIndexAt(x, y, z);
            cursor++;
            budget--;
            if (!palette.isVoid(idx) && !palette.isAir(idx)) {
                BlockPos pos = worldOf(x, y, z);
                level.getBlockState(pos).updateNeighbourShapes(level, pos, Block.UPDATE_CLIENTS);
            }
            if ((cursor & 255) == 0 && System.nanoTime() > deadline) {
                return 0;
            }
        }
        if (cursor >= total) {
            phase = settings.terrain() == TerrainMode.ENCAPSULATED ? Phase.SHELL : Phase.BLOCK_ENTITIES;
            listIndex = 0;
        }
        return budget;
    }

    private void blockEntities() {
        for (SchemBlockEntity be : file.blockEntities()) {
            BlockPos pos = worldOf(be.pos().getX(), be.pos().getY(), be.pos().getZ());
            CompoundTag tag = be.data().copy();
            tag.putString("id", be.id());
            tag.putInt("x", pos.getX());
            tag.putInt("y", pos.getY());
            tag.putInt("z", pos.getZ());
            BlockEntity existing = level.getBlockEntity(pos);
            if (existing != null) {
                existing.load(tag);
                existing.setChanged();
            } else {
                BlockEntity created = BlockEntity.loadStatic(pos, level.getBlockState(pos), tag);
                if (created != null) {
                    level.getChunkAt(pos).setBlockEntity(created);
                }
            }
        }
        phase = Phase.ENTITIES;
    }

    private void entities() {
        BlockPos o = file.offset();
        for (SchemEntity se : file.entities()) {
            Vec3 rel = new Vec3(o.getX() + se.pos().x, o.getY() + se.pos().y, o.getZ() + se.pos().z);
            Vec3 t = SchemTransform.apply(rel, settings.rotation(), settings.mirror());
            Vec3 at = new Vec3(origin.getX() + t.x, origin.getY() + t.y, origin.getZ() + t.z);
            CompoundTag tag = se.data().copy();
            tag.putString("id", se.id());
            ListTag pos = new ListTag();
            pos.add(DoubleTag.valueOf(at.x));
            pos.add(DoubleTag.valueOf(at.y));
            pos.add(DoubleTag.valueOf(at.z));
            tag.put("Pos", pos);
            tag.remove("UUID");
            EntityType.create(tag, level).ifPresent(e -> {
                float yaw = e.rotate(settings.rotation());
                yaw += e.getYRot() - e.mirror(settings.mirror());
                e.moveTo(at.x, at.y, at.z, yaw, e.getXRot());
                level.addFreshEntityWithPassengers(e);
            });
        }
        phase = Phase.SETTING_MARKERS;
    }

    private void settingMarkers() {
        for (Map.Entry<BlockPos, Consumer<ServerLevel>> m : settings.markers().entrySet()) {
            m.getValue().accept(level);
        }
        phase = Phase.FILE_MARKERS;
    }

    private void fileMarkers() {
        for (SchemMarker m : file.markers()) {
            SchemMarkers.apply(m, level, worldOf(m.pos().getX(), m.pos().getY(), m.pos().getZ()), settings.rotation(), level.getRandom());
        }
        phase = Phase.DONE;
    }
}
