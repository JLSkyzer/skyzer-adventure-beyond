package fr.eriniumgroup.skyzer.space.city.quarter;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Progression de chaque joueur dans la Cité. Bornée : une entrée par joueur, des champs de taille fixe (cinq quartiers,
 * quelques récompenses en attente).
 */
public final class QuarterProgress extends SavedData {

    public static final String NAME = "skyzer_beyond_city_progress";

    public static final class Entry {
        final Map<Quarter, Long> lastSuccess = new EnumMap<>(Quarter.class);
        final Map<Quarter, Long> lockedUntil = new EnumMap<>(Quarter.class);
        public final Set<Quarter> everDone = EnumSet.noneOf(Quarter.class);
        /** 0 : jamais vaincu l'Écho. */
        public long bossFirstDefeat;
        public int bossDefeats;
        /** Dernier butin complet de l'Écho (0 : jamais). */
        public long bossLoot;
        /** A atteint le système Skyzer (lune, Cité ou orbites). */
        public boolean visited;
        /** Dernière Résonance dont le bonus a été pris. */
        public String resonanceUsed = "";
        /** Gains dus à la prochaine connexion ({@code quarter:<id>}, {@code chronicle:<quête>}). */
        public final Set<String> pending = new LinkedHashSet<>();

        public long lastSuccess(Quarter q) {
            return lastSuccess.getOrDefault(q, 0L);
        }

        public long lockedUntil(Quarter q) {
            return lockedUntil.getOrDefault(q, 0L);
        }
    }

    private final Map<UUID, Entry> players = new LinkedHashMap<>();

    public static QuarterProgress get(MinecraftServer server) {
        return SkyzerData.get(server, NAME, QuarterProgress::load, QuarterProgress::new);
    }

    /** Lecture seule : un joueur inconnu rend une entrée vide non enregistrée. */
    public Entry peek(UUID id) {
        Entry e = players.get(id);
        return e == null ? new Entry() : e;
    }

    private Entry entry(UUID id) {
        setDirty();
        return players.computeIfAbsent(id, k -> new Entry());
    }

    public void succeed(UUID id, Quarter q, long now, @Nullable String resonanceId) {
        Entry e = entry(id);
        e.lastSuccess.put(q, now);
        e.lockedUntil.remove(q);
        e.everDone.add(q);
        if (resonanceId != null) {
            e.resonanceUsed = resonanceId;
        }
    }

    public void lock(UUID id, Quarter q, long until) {
        entry(id).lockedUntil.put(q, until);
    }

    /** Vrai à la première défaite de l'Écho. */
    public boolean recordBossDefeat(UUID id, long now) {
        Entry e = entry(id);
        e.bossDefeats++;
        if (e.bossFirstDefeat != 0) {
            return false;
        }
        e.bossFirstDefeat = now;
        return true;
    }

    public void markBossLoot(UUID id, long now) {
        entry(id).bossLoot = now;
    }

    public void markVisited(UUID id) {
        if (!peek(id).visited) {
            entry(id).visited = true;
        }
    }

    public void addPending(UUID id, String what) {
        Entry e = entry(id);
        if (e.pending.size() < 16) {
            e.pending.add(what);
        }
    }

    /** Retire et rend les gains en attente. */
    public List<String> takePending(UUID id) {
        Entry e = players.get(id);
        if (e == null || e.pending.isEmpty()) {
            return List.of();
        }
        List<String> out = new ArrayList<>(e.pending);
        e.pending.clear();
        setDirty();
        return out;
    }

    public void resetQuarter(UUID id, Quarter q) {
        Entry e = entry(id);
        e.lastSuccess.remove(q);
        e.lockedUntil.remove(q);
        e.everDone.remove(q);
    }

    public void resetBoss(UUID id) {
        Entry e = entry(id);
        e.bossFirstDefeat = 0;
        e.bossDefeats = 0;
        e.bossLoot = 0;
    }

    /** Premiers vainqueurs de l'Écho, du plus ancien au plus récent. */
    public List<Map.Entry<UUID, Long>> bossWinners(int n) {
        return players.entrySet().stream().filter(e -> e.getValue().bossFirstDefeat > 0)
                .map(e -> Map.entry(e.getKey(), e.getValue().bossFirstDefeat))
                .sorted(Map.Entry.comparingByValue()).limit(Math.max(0, n)).toList();
    }

    public static QuarterProgress load(CompoundTag tag) {
        QuarterProgress out = new QuarterProgress();
        for (Tag t : tag.getList("players", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            if (!c.hasUUID("id")) {
                continue;
            }
            Entry e = new Entry();
            for (Quarter q : Quarter.values()) {
                if (c.getLong("last_" + q.id()) > 0) {
                    e.lastSuccess.put(q, c.getLong("last_" + q.id()));
                }
                if (c.getLong("lock_" + q.id()) > 0) {
                    e.lockedUntil.put(q, c.getLong("lock_" + q.id()));
                }
                if (c.getBoolean("done_" + q.id())) {
                    e.everDone.add(q);
                }
            }
            e.bossFirstDefeat = c.getLong("boss_first");
            e.bossDefeats = c.getInt("boss_count");
            e.bossLoot = c.getLong("boss_loot");
            e.visited = c.getBoolean("visited");
            e.resonanceUsed = c.getString("resonance");
            for (Tag s : c.getList("pending", Tag.TAG_STRING)) {
                e.pending.add(s.getAsString());
            }
            out.players.put(c.getUUID("id"), e);
        }
        return out;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        players.forEach((id, e) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", id);
            e.lastSuccess.forEach((q, v) -> c.putLong("last_" + q.id(), v));
            e.lockedUntil.forEach((q, v) -> c.putLong("lock_" + q.id(), v));
            e.everDone.forEach(q -> c.putBoolean("done_" + q.id(), true));
            c.putLong("boss_first", e.bossFirstDefeat);
            c.putInt("boss_count", e.bossDefeats);
            c.putLong("boss_loot", e.bossLoot);
            c.putBoolean("visited", e.visited);
            c.putString("resonance", e.resonanceUsed);
            ListTag pending = new ListTag();
            e.pending.forEach(s -> pending.add(StringTag.valueOf(s)));
            c.put("pending", pending);
            list.add(c);
        });
        tag.put("players", list);
        return tag;
    }
}
