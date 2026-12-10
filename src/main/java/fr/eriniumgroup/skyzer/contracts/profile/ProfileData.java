package fr.eriniumgroup.skyzer.contracts.profile;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.*;

/** Titres et cosmétiques de chaque joueur (SavedData « profiles »). */
public final class ProfileData extends SavedData {

    static final class Profile {
        final Set<String> titles = new LinkedHashSet<>();
        final Set<String> cosmetics = new LinkedHashSet<>();
        @Nullable
        String title;
        @Nullable
        String particle;
        @Nullable
        String frame;
    }

    final Map<UUID, Profile> players = new LinkedHashMap<>();

    static ProfileData get(MinecraftServer server) {
        return SkyzerData.get(server, "profiles", ProfileData::load, ProfileData::new);
    }

    Profile edit(UUID id) {
        return players.computeIfAbsent(id, k -> new Profile());
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag all = new CompoundTag();
        players.forEach((id, p) -> {
            CompoundTag t = new CompoundTag();
            t.put("Titles", strings(p.titles));
            t.put("Cosmetics", strings(p.cosmetics));
            if (p.title != null) {
                t.putString("Title", p.title);
            }
            if (p.particle != null) {
                t.putString("Particle", p.particle);
            }
            if (p.frame != null) {
                t.putString("Frame", p.frame);
            }
            all.put(id.toString(), t);
        });
        tag.put("Players", all);
        return tag;
    }

    private static ListTag strings(Set<String> values) {
        ListTag list = new ListTag();
        values.forEach(v -> list.add(StringTag.valueOf(v)));
        return list;
    }

    static ProfileData load(CompoundTag tag) {
        ProfileData data = new ProfileData();
        CompoundTag all = tag.getCompound("Players");
        for (String key : all.getAllKeys()) {
            UUID id;
            try {
                id = UUID.fromString(key);
            } catch (IllegalArgumentException e) {
                continue;
            }
            CompoundTag t = all.getCompound(key);
            Profile p = data.edit(id);
            t.getList("Titles", Tag.TAG_STRING).forEach(e -> p.titles.add(e.getAsString()));
            t.getList("Cosmetics", Tag.TAG_STRING).forEach(e -> p.cosmetics.add(e.getAsString()));
            p.title = t.contains("Title") ? t.getString("Title") : null;
            p.particle = t.contains("Particle") ? t.getString("Particle") : null;
            p.frame = t.contains("Frame") ? t.getString("Frame") : null;
        }
        return data;
    }
}
