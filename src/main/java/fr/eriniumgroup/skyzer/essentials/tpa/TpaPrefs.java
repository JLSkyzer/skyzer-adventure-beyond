package fr.eriniumgroup.skyzer.essentials.tpa;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Joueurs qui refusent toutes les demandes de téléportation. */
public final class TpaPrefs extends SavedData {

    private final Set<UUID> closed = new HashSet<>();

    public static TpaPrefs get(MinecraftServer server) {
        return SkyzerData.get(server, "essentials_tpa", TpaPrefs::load, TpaPrefs::new);
    }

    public boolean refuses(UUID id) {
        return closed.contains(id);
    }

    /** Bascule ; vrai si les demandes sont désormais refusées. */
    public boolean toggle(UUID id) {
        boolean now = closed.add(id);
        if (!now) {
            closed.remove(id);
        }
        setDirty();
        return now;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag l = new ListTag();
        closed.forEach(u -> l.add(NbtUtils.createUUID(u)));
        tag.put("closed", l);
        return tag;
    }

    static TpaPrefs load(CompoundTag tag) {
        TpaPrefs p = new TpaPrefs();
        for (Tag t : tag.getList("closed", Tag.TAG_INT_ARRAY)) {
            p.closed.add(NbtUtils.loadUUID(t));
        }
        return p;
    }
}
