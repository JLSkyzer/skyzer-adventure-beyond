package fr.eriniumgroup.skyzer.spawn.welcome;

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

/** Joueurs à qui l'accueil a déjà été ouvert automatiquement. */
public final class WelcomeSeen extends SavedData {

    private final Set<UUID> seen = new HashSet<>();

    public static WelcomeSeen get(MinecraftServer server) {
        return SkyzerData.get(server, "skyzer_beyond_welcome_seen", WelcomeSeen::load, WelcomeSeen::new);
    }

    /** Marque le joueur ; vrai la première fois seulement. */
    public boolean markFirst(UUID id) {
        boolean added = seen.add(id);
        if (added) {
            setDirty();
        }
        return added;
    }

    public boolean has(UUID id) {
        return seen.contains(id);
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag l = new ListTag();
        seen.forEach(u -> l.add(NbtUtils.createUUID(u)));
        tag.put("Seen", l);
        return tag;
    }

    static WelcomeSeen load(CompoundTag tag) {
        WelcomeSeen s = new WelcomeSeen();
        for (Tag t : tag.getList("Seen", Tag.TAG_INT_ARRAY)) {
            s.seen.add(NbtUtils.loadUUID(t));
        }
        return s;
    }
}
