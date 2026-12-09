package fr.eriniumgroup.skyzer.schem;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Lecteur maison du format Sponge Schematic (versions 2 et 3), écrit d'après la spécification publique
 * ({@code SpongePowered/Schematic-Specification}). Aucun code de WorldEdit (GPL v3) n'est repris.
 */
public final class SchemReader {

    private SchemReader() {}

    public static SchemFile read(InputStream in) throws IOException {
        CompoundTag root;
        try {
            root = NbtIo.readCompressed(in);
        } catch (IOException | RuntimeException e) {
            throw new SchemFormatException("Fichier tronqué ou illisible : " + e.getMessage(), e);
        }
        CompoundTag s = root.contains("Schematic", Tag.TAG_COMPOUND) ? root.getCompound("Schematic") : root;
        if (!s.contains("Version", Tag.TAG_INT)) {
            throw new SchemFormatException("Version absente");
        }
        int version = s.getInt("Version");
        if (version != 2 && version != 3) {
            throw new SchemFormatException("Version " + version + " non prise en charge (2 ou 3)");
        }
        int w = dim(s, "Width"), h = dim(s, "Height"), l = dim(s, "Length");
        CompoundTag meta = s.contains("Metadata", Tag.TAG_COMPOUND) ? s.getCompound("Metadata") : new CompoundTag();
        BlockPos offset = offset(s, meta);

        CompoundTag blocks = version == 3 ? s.getCompound("Blocks") : s;
        CompoundTag paletteTag = blocks.getCompound("Palette");
        if (paletteTag.isEmpty()) {
            throw new SchemFormatException("Palette absente");
        }
        String[] byId = new String[paletteTag.size()];
        for (String key : paletteTag.getAllKeys()) {
            int id = paletteTag.getInt(key);
            if (id < 0 || id >= byId.length || byId[id] != null) {
                throw new SchemFormatException("Palette : identifiant " + id + " invalide");
            }
            byId[id] = key;
        }
        String dataKey = version == 3 ? "Data" : "BlockData";
        if (!blocks.contains(dataKey, Tag.TAG_BYTE_ARRAY)) {
            throw new SchemFormatException("BlockData absent");
        }
        long cells = (long) w * h * l;
        if (cells > Integer.MAX_VALUE) {
            throw new SchemFormatException("Dimensions trop grandes");
        }
        int[] indices = Varints.decode(blocks.getByteArray(dataKey), (int) cells);
        for (int idx : indices) {
            if (idx >= byId.length) {
                throw new SchemFormatException("BlockData : indice " + idx + " hors palette");
            }
        }

        List<SchemBlockEntity> bes = new ArrayList<>();
        for (Tag t : blocks.getList("BlockEntities", Tag.TAG_COMPOUND)) {
            CompoundTag c = ((CompoundTag) t).copy();
            int[] p = c.getIntArray("Pos");
            if (p.length != 3) {
                throw new SchemFormatException("BlockEntities : Pos invalide");
            }
            String id = c.getString("Id");
            CompoundTag data;
            if (version == 3) {
                data = c.getCompound("Data").copy();
            } else {
                c.remove("Pos");
                c.remove("Id");
                data = c;
            }
            bes.add(new SchemBlockEntity(new BlockPos(p[0], p[1], p[2]), id, data));
        }

        List<SchemEntity> ents = new ArrayList<>();
        for (Tag t : s.getList("Entities", Tag.TAG_COMPOUND)) {
            CompoundTag c = ((CompoundTag) t).copy();
            ListTag p = c.getList("Pos", Tag.TAG_DOUBLE);
            if (p.size() != 3) {
                throw new SchemFormatException("Entities : Pos invalide");
            }
            String id = c.getString("Id");
            CompoundTag data;
            if (version == 3) {
                data = c.getCompound("Data").copy();
            } else {
                c.remove("Pos");
                c.remove("Id");
                data = c;
            }
            ents.add(new SchemEntity(new Vec3(p.getDouble(0), p.getDouble(1), p.getDouble(2)), id, data));
        }

        List<SchemMarker> markers = new ArrayList<>();
        for (Tag t : meta.getList("SkyzerMarqueurs", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            int[] p = c.getIntArray("Pos");
            if (p.length != 3) {
                throw new SchemFormatException("SkyzerMarqueurs : Pos invalide");
            }
            markers.add(new SchemMarker(c.getString("Type"), new BlockPos(p[0], p[1], p[2]), c.getCompound("Data").copy()));
        }

        return new SchemFile(w, h, l, version, s.getInt("DataVersion"), offset, List.of(byId), indices, bes, ents, meta, markers);
    }

    private static int dim(CompoundTag s, String key) throws SchemFormatException {
        if (!s.contains(key, Tag.TAG_ANY_NUMERIC)) {
            throw new SchemFormatException(key + " absent");
        }
        int v = s.getInt(key) & 0xFFFF;
        if (v <= 0) {
            throw new SchemFormatException(key + " invalide");
        }
        return v;
    }

    /** Les fichiers de WorldEdit portent {@code WEOffset*} dans les métadonnées ; ceux du mod, {@code Offset}. */
    private static BlockPos offset(CompoundTag s, CompoundTag meta) {
        if (meta.contains("WEOffsetX") || meta.contains("WEOffsetY") || meta.contains("WEOffsetZ")) {
            return new BlockPos(meta.getInt("WEOffsetX"), meta.getInt("WEOffsetY"), meta.getInt("WEOffsetZ"));
        }
        int[] o = s.getIntArray("Offset");
        return o.length == 3 ? new BlockPos(o[0], o[1], o[2]) : BlockPos.ZERO;
    }
}
