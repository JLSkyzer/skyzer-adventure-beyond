package fr.eriniumgroup.skyzer.schem;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Contenu d'un {@code .schem} Sponge v2 ou v3, indexé {@code x + z * largeur + y * largeur * longueur}. */
public final class SchemFile {

    private final int width, height, length, version, dataVersion;
    private final BlockPos offset;
    private final List<String> palette;
    private final int[] indices;
    private final List<SchemBlockEntity> blockEntities;
    private final List<SchemEntity> entities;
    private final CompoundTag metadata;
    private final List<SchemMarker> markers;

    SchemFile(int width, int height, int length, int version, int dataVersion, BlockPos offset, List<String> palette, int[] indices,
              List<SchemBlockEntity> blockEntities, List<SchemEntity> entities, CompoundTag metadata, List<SchemMarker> markers) {
        this.width = width;
        this.height = height;
        this.length = length;
        this.version = version;
        this.dataVersion = dataVersion;
        this.offset = offset;
        this.palette = List.copyOf(palette);
        this.indices = indices;
        this.blockEntities = List.copyOf(blockEntities);
        this.entities = List.copyOf(entities);
        this.metadata = metadata;
        this.markers = List.copyOf(markers);
    }

    public int width() { return width; }
    public int height() { return height; }
    public int length() { return length; }
    public int version() { return version; }
    public int dataVersion() { return dataVersion; }
    public BlockPos offset() { return offset; }
    public List<String> palette() { return palette; }
    public List<SchemBlockEntity> blockEntities() { return blockEntities; }
    public List<SchemEntity> entities() { return entities; }
    public CompoundTag metadata() { return metadata; }
    public List<SchemMarker> markers() { return markers; }

    public int paletteIndexAt(int x, int y, int z) {
        return indices[index(x, y, z)];
    }

    public int index(int x, int y, int z) {
        if (x < 0 || y < 0 || z < 0 || x >= width || y >= height || z >= length) {
            throw new IndexOutOfBoundsException("(" + x + "," + y + "," + z + ") hors de " + width + "x" + height + "x" + length);
        }
        return x + z * width + y * width * length;
    }

    public String stateStringAt(int x, int y, int z) {
        return palette.get(paletteIndexAt(x, y, z));
    }

    private volatile SchemPalette resolved;

    /** Palette résolue paresseusement (registre de blocs et bloc de repli courants). */
    public SchemPalette resolvedPalette() {
        SchemPalette r = resolved;
        if (r == null) {
            r = SchemPalette.forFile(this);
            resolved = r;
        }
        return r;
    }

    public BlockState stateAt(int x, int y, int z) {
        return resolvedPalette().state(paletteIndexAt(x, y, z));
    }
}
