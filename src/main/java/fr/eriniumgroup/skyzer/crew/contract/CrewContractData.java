package fr.eriniumgroup.skyzer.crew.contract;

import fr.eriniumgroup.skyzer.contracts.model.Contract;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** {@code <monde>/skyzer_beyond/crew_contracts.dat}. */
final class CrewContractData extends SavedData {

    static final class Entry {
        /** Semaine du dernier tirage : ne recule jamais. */
        long week = Long.MIN_VALUE;
        @Nullable
        Contract contract;
        /** Ce que chacun a apporté cette semaine. */
        final Map<UUID, Long> parts = new LinkedHashMap<>();
        int completed;
        /** Semaine du dernier changement payé. */
        long changedWeek = Long.MIN_VALUE;
    }

    final Map<UUID, Entry> crews = new HashMap<>();

    static CrewContractData load(CompoundTag tag) {
        CrewContractData d = new CrewContractData();
        for (Tag x : tag.getList("crews", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            Entry e = new Entry();
            e.week = t.getLong("week");
            e.completed = t.getInt("completed");
            e.changedWeek = t.contains("changed") ? t.getLong("changed") : Long.MIN_VALUE;
            if (t.contains("contract")) {
                e.contract = Contract.load(t.getCompound("contract"));
            }
            for (Tag y : t.getList("parts", Tag.TAG_COMPOUND)) {
                e.parts.put(((CompoundTag) y).getUUID("id"), ((CompoundTag) y).getLong("n"));
            }
            d.crews.put(t.getUUID("id"), e);
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        crews.forEach((id, e) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", id);
            t.putLong("week", e.week);
            t.putInt("completed", e.completed);
            t.putLong("changed", e.changedWeek);
            if (e.contract != null) {
                t.put("contract", e.contract.save());
            }
            ListTag parts = new ListTag();
            e.parts.forEach((p, n) -> {
                CompoundTag c = new CompoundTag();
                c.putUUID("id", p);
                c.putLong("n", n);
                parts.add(c);
            });
            t.put("parts", parts);
            list.add(t);
        });
        tag.put("crews", list);
        return tag;
    }
}
