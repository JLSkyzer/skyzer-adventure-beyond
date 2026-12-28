package fr.eriniumgroup.skyzer.essentials.inspect;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.essentials.util.Hidden;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** États persistants du staff : invisible, invulnérable, vol. */
public final class FlagsData extends SavedData {

    public enum Flag {
        VANISH, GOD, FLY,
        /** Lit les messages privés des autres. */
        SPY
    }

    private final Set<UUID> vanish = new HashSet<>(), god = new HashSet<>(), fly = new HashSet<>(), spy = new HashSet<>();

    public static FlagsData get(MinecraftServer server) {
        FlagsData d = SkyzerData.get(server, "essentials_flags", FlagsData::load, FlagsData::new);
        d.vanish.forEach(u -> Hidden.set(u, true));
        return d;
    }

    private Set<UUID> set(Flag f) {
        return switch (f) {
            case VANISH -> vanish;
            case GOD -> god;
            case FLY -> fly;
            case SPY -> spy;
        };
    }

    public boolean has(Flag f, UUID id) {
        return set(f).contains(id);
    }

    /** Bascule et rend le nouvel état. */
    public boolean toggle(Flag f, UUID id) {
        Set<UUID> s = set(f);
        boolean now = s.add(id);
        if (!now) {
            s.remove(id);
        }
        if (f == Flag.VANISH) {
            Hidden.set(id, now);
        }
        setDirty();
        return now;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        for (Flag f : Flag.values()) {
            ListTag l = new ListTag();
            set(f).forEach(u -> l.add(NbtUtils.createUUID(u)));
            tag.put(f.name(), l);
        }
        return tag;
    }

    public static FlagsData load(CompoundTag tag) {
        FlagsData d = new FlagsData();
        for (Flag f : Flag.values()) {
            for (Tag t : tag.getList(f.name(), Tag.TAG_INT_ARRAY)) {
                d.set(f).add(NbtUtils.loadUUID(t));
            }
        }
        return d;
    }
}
