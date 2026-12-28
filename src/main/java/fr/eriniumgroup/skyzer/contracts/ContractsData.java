package fr.eriniumgroup.skyzer.contracts;

import fr.eriniumgroup.skyzer.contracts.model.Contract;
import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Contrats et compteurs de chaque joueur (SavedData « contracts »). */
public final class ContractsData extends SavedData {

    static final class Entry {
        String name = "";
        final List<Contract> contracts = new ArrayList<>();
        long dailyKey = Long.MIN_VALUE;
        long weeklyKey = Long.MIN_VALUE;
        int rerollsToday;
        int completedWeek;
        long completedTotal;
        /** Points de difficulté : 1, 2 ou 3 par Contrat rempli. */
        int weekPoints;
        long totalPoints;
        /** Heure du dernier Contrat rempli : à égalité, le premier arrivé passe devant. */
        long lastDone;
    }

    final Map<UUID, Entry> players = new LinkedHashMap<>();

    public static ContractsData get(MinecraftServer server) {
        return SkyzerData.get(server, "contracts", ContractsData::load, ContractsData::new);
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag all = new CompoundTag();
        players.forEach((id, e) -> {
            CompoundTag p = new CompoundTag();
            p.putString("Name", e.name);
            p.putLong("DailyKey", e.dailyKey);
            p.putLong("WeeklyKey", e.weeklyKey);
            p.putInt("Rerolls", e.rerollsToday);
            p.putInt("Week", e.completedWeek);
            p.putLong("Total", e.completedTotal);
            p.putInt("WeekPoints", e.weekPoints);
            p.putLong("TotalPoints", e.totalPoints);
            p.putLong("LastDone", e.lastDone);
            ListTag list = new ListTag();
            e.contracts.forEach(c -> list.add(c.save()));
            p.put("Contracts", list);
            all.put(id.toString(), p);
        });
        tag.put("Players", all);
        return tag;
    }

    static ContractsData load(CompoundTag tag) {
        ContractsData data = new ContractsData();
        CompoundTag all = tag.getCompound("Players");
        for (String key : all.getAllKeys()) {
            UUID id;
            try {
                id = UUID.fromString(key);
            } catch (IllegalArgumentException e) {
                continue;
            }
            CompoundTag p = all.getCompound(key);
            Entry e = new Entry();
            e.name = p.getString("Name");
            e.dailyKey = p.getLong("DailyKey");
            e.weeklyKey = p.getLong("WeeklyKey");
            e.rerollsToday = p.getInt("Rerolls");
            e.completedWeek = p.getInt("Week");
            e.completedTotal = p.getLong("Total");
            // avant les points, chaque Contrat rempli en valait un
            e.weekPoints = p.contains("WeekPoints") ? p.getInt("WeekPoints") : e.completedWeek;
            e.totalPoints = p.contains("TotalPoints") ? p.getLong("TotalPoints") : e.completedTotal;
            e.lastDone = p.getLong("LastDone");
            for (Tag t : p.getList("Contracts", Tag.TAG_COMPOUND)) {
                Contract c = Contract.load((CompoundTag) t);
                if (c != null) {
                    e.contracts.add(c);
                }
            }
            data.players.put(id, e);
        }
        return data;
    }
}
