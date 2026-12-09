package fr.eriniumgroup.skyzer.essentials.chat;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/** Qui ignore qui : filtre les canaux privés (/msg, /r, /mail, /tpa, trade), pas le chat public. */
public final class IgnoreService extends SavedData {

    private final Map<UUID, Set<UUID>> ignored = new HashMap<>();

    public static IgnoreService get(MinecraftServer server) {
        return SkyzerData.get(server, "essentials_ignore", IgnoreService::load, IgnoreService::new);
    }

    public boolean isIgnoring(UUID receiver, UUID sender) {
        return ignored.getOrDefault(receiver, Set.of()).contains(sender);
    }

    /** @return vrai si la cible est désormais ignorée. */
    public boolean toggle(UUID owner, UUID target) {
        Set<UUID> s = ignored.computeIfAbsent(owner, k -> new LinkedHashSet<>());
        boolean now = s.add(target);
        if (!now) {
            s.remove(target);
        }
        setDirty();
        return now;
    }

    public Set<UUID> ignored(UUID owner) {
        return Set.copyOf(ignored.getOrDefault(owner, Set.of()));
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        ignored.forEach((o, set) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("owner", o);
            ListTag l = new ListTag();
            set.forEach(u -> l.add(NbtUtils.createUUID(u)));
            c.put("targets", l);
            list.add(c);
        });
        tag.put("ignore", list);
        return tag;
    }

    public static IgnoreService load(CompoundTag tag) {
        IgnoreService s = new IgnoreService();
        for (Tag t : tag.getList("ignore", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Set<UUID> set = new LinkedHashSet<>();
            for (Tag u : c.getList("targets", Tag.TAG_INT_ARRAY)) {
                set.add(NbtUtils.loadUUID(u));
            }
            s.ignored.put(c.getUUID("owner"), set);
        }
        return s;
    }
}
