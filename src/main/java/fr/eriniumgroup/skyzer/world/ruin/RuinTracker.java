package fr.eriniumgroup.skyzer.world.ruin;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Ruines explorées et pillées. Une entrée par Ruine visitée (elles sont espacées de centaines de blocs au moins), et au
 * plus {@link #MAX_PILLAGERS} pillards par Ruine (joueurs et équipes).
 */
public final class RuinTracker extends SavedData {

    public static final int MAX_PILLAGERS = 256;
    private static final int MAX_FINDERS = 4096;
    public static final long ALERT_TICKS = 600;

    private static final class Entry {
        boolean explored;
        long alertUntil;
        /** Dernier passage d'un joueur, heure réelle (0 : inconnu). */
        long lastVisit;
        final Set<UUID> pillagers = new LinkedHashSet<>();
        final Set<UUID> finders = new HashSet<>();
    }

    private final Map<RuinKey, Entry> entries = new LinkedHashMap<>();

    public static RuinTracker get(MinecraftServer server) {
        return SkyzerData.get(server, "skyzer_beyond_ruins", RuinTracker::load, RuinTracker::new);
    }

    public boolean isExplored(RuinKey key) {
        Entry e = entries.get(key);
        return e != null && e.explored;
    }

    public void markExplored(RuinKey key) {
        Entry e = entry(key);
        if (!e.explored) {
            e.explored = true;
            setDirty();
        }
    }

    /** Marque la Ruine explorée ; vrai si ce joueur n'y était jamais venu. */
    public boolean discover(RuinKey key, UUID player) {
        markExplored(key);
        Entry e = entry(key);
        boolean added = e.finders.size() < MAX_FINDERS && e.finders.add(player);
        if (added) {
            setDirty();
        }
        return added;
    }

    /** Ce joueur y est-il déjà venu lui-même ? */
    public boolean found(RuinKey key, UUID player) {
        Entry e = entries.get(key);
        return e != null && e.finders.contains(player);
    }

    /** Personne n'y est venu depuis {@code after} millisecondes. */
    public boolean deserted(RuinKey key, long now, long after) {
        Entry e = entries.get(key);
        return e != null && e.lastVisit > 0 && now - e.lastVisit >= after;
    }

    public void visited(RuinKey key, long now) {
        Entry e = entry(key);
        // à la minute près : pas une écriture par passage
        if (Math.abs(now - e.lastVisit) >= 60_000) {
            e.lastVisit = now;
            setDirty();
        }
    }

    /** @param who joueur ou clé d'équipe */
    public boolean isPillager(RuinKey key, UUID who) {
        Entry e = entries.get(key);
        return e != null && e.pillagers.contains(who);
    }

    public int pillagerCount(RuinKey key) {
        Entry e = entries.get(key);
        return e == null ? 0 : e.pillagers.size();
    }

    /** @return vrai si ce joueur n'avait pas encore pillé cette Ruine */
    public boolean markPillaged(RuinKey key, UUID who, long gameTime) {
        Entry e = entry(key);
        boolean added = e.pillagers.size() < MAX_PILLAGERS && e.pillagers.add(who);
        e.alertUntil = gameTime + ALERT_TICKS;
        setDirty();
        return added;
    }

    public long alertUntil(RuinKey key) {
        Entry e = entries.get(key);
        return e == null ? 0 : e.alertUntil;
    }

    /** Oublie une Ruine (commande du staff). */
    public void reset(RuinKey key) {
        if (entries.remove(key) != null) {
            setDirty();
        }
    }

    private Entry entry(RuinKey key) {
        return entries.computeIfAbsent(key, k -> new Entry());
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        entries.forEach((key, e) -> RuinKey.CODEC.encodeStart(NbtOps.INSTANCE, key).result().ifPresent(k -> {
            CompoundTag t = new CompoundTag();
            t.put("Key", k);
            t.putBoolean("Explored", e.explored);
            t.putLong("Alert", e.alertUntil);
            t.putLong("Visit", e.lastVisit);
            ListTag who = new ListTag();
            e.pillagers.forEach(id -> who.add(NbtUtils.createUUID(id)));
            t.put("Pillagers", who);
            ListTag found = new ListTag();
            e.finders.forEach(id -> found.add(NbtUtils.createUUID(id)));
            t.put("Finders", found);
            list.add(t);
        }));
        tag.put("Ruins", list);
        return tag;
    }

    static RuinTracker load(CompoundTag tag) {
        RuinTracker out = new RuinTracker();
        Map<RuinKey, Entry> loaded = new HashMap<>();
        for (Tag raw : tag.getList("Ruins", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            RuinKey.CODEC.parse(NbtOps.INSTANCE, t.get("Key")).result().ifPresent(key -> {
                Entry e = new Entry();
                e.explored = t.getBoolean("Explored");
                e.alertUntil = t.getLong("Alert");
                e.lastVisit = t.getLong("Visit");
                for (Tag id : t.getList("Pillagers", Tag.TAG_INT_ARRAY)) {
                    e.pillagers.add(NbtUtils.loadUUID(id));
                }
                for (Tag id : t.getList("Finders", Tag.TAG_INT_ARRAY)) {
                    e.finders.add(NbtUtils.loadUUID(id));
                }
                loaded.put(key, e);
            });
        }
        out.entries.putAll(loaded);
        return out;
    }
}
