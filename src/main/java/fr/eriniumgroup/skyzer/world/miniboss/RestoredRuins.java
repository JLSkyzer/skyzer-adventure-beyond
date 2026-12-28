package fr.eriniumgroup.skyzer.world.miniboss;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashSet;
import java.util.Set;

/** Ruines déjà restaurées (dimension + chunk de départ) : une Ruine ne se restaure qu'une fois, jusqu'à son réveil. */
public final class RestoredRuins extends SavedData {

    private static final String NAME = "restored_ruins";

    private final Set<String> keys = new LinkedHashSet<>();

    public static RestoredRuins get(MinecraftServer server) {
        return SkyzerData.get(server, NAME, RestoredRuins::load, RestoredRuins::new);
    }

    private static String key(ResourceKey<Level> dim, ChunkPos start) {
        return dim.location() + "@" + start.x + "," + start.z;
    }

    /** {@code false} si elle l'était déjà. */
    public boolean markRestored(ResourceKey<Level> dim, ChunkPos start) {
        boolean added = keys.add(key(dim, start));
        if (added) {
            setDirty();
        }
        return added;
    }

    /** Elle pourra être restaurée de nouveau. */
    public void forget(ResourceKey<Level> dim, ChunkPos start) {
        if (keys.remove(key(dim, start))) {
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        keys.forEach(k -> list.add(StringTag.valueOf(k)));
        tag.put("ruins", list);
        return tag;
    }

    private static RestoredRuins load(CompoundTag tag) {
        RestoredRuins out = new RestoredRuins();
        ListTag list = tag.getList("ruins", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            out.keys.add(list.getString(i));
        }
        return out;
    }
}
