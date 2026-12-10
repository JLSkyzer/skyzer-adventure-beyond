package fr.eriniumgroup.skyzer.codex.daily;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** SavedData « skyzer_beyond_daily » : par joueur, le dernier jour, la série et le prochain changement de jour. */
public final class DailyData extends SavedData {

    /** {@code nextReset} : changement de jour prévu à la réclamation (epoch en ms) ; 0 : aucun verrou. */
    public record Entry(StreakState state, int streak, int best, long nextReset) {

        public static final Entry NONE = new Entry(StreakState.NONE, 0, 0);

        public Entry(StreakState state, int streak, int best) {
            this(state, streak, best, 0);
        }
    }

    private final Map<UUID, Entry> players = new LinkedHashMap<>();

    public static DailyData get(MinecraftServer server) {
        return SkyzerData.get(server, "skyzer_beyond_daily", DailyData::load, DailyData::new);
    }

    public Entry entry(UUID player) {
        return players.getOrDefault(player, Entry.NONE);
    }

    public void put(UUID player, Entry entry) {
        players.put(player, entry);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag all = new CompoundTag();
        players.forEach((id, e) -> {
            CompoundTag p = new CompoundTag();
            p.putLong("Day", e.state().lastClaimDay());
            p.putInt("Index", e.state().lastIndex());
            p.putInt("Streak", e.streak());
            p.putInt("Best", e.best());
            p.putLong("NextReset", e.nextReset());
            all.put(id.toString(), p);
        });
        tag.put("Players", all);
        return tag;
    }

    static DailyData load(CompoundTag tag) {
        DailyData data = new DailyData();
        CompoundTag all = tag.getCompound("Players");
        for (String key : all.getAllKeys()) {
            try {
                CompoundTag p = all.getCompound(key);
                data.players.put(UUID.fromString(key), new Entry(
                        new StreakState(p.getLong("Day"), p.getInt("Index")), p.getInt("Streak"), p.getInt("Best"),
                        p.getLong("NextReset")));
            } catch (IllegalArgumentException ignored) {
                // entrée illisible : ignorée
            }
        }
        return data;
    }
}
