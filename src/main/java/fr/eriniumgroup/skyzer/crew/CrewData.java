package fr.eriniumgroup.skyzer.crew;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** {@code <monde>/skyzer_beyond/crews.dat}. */
final class CrewData extends SavedData {

    final Map<UUID, Crew> crews = new LinkedHashMap<>();

    static CrewData load(CompoundTag tag) {
        CrewData d = new CrewData();
        for (Tag t : tag.getList("crews", Tag.TAG_COMPOUND)) {
            Crew c = Crew.load((CompoundTag) t);
            if (c != null) {
                d.crews.put(c.id(), c);
            }
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        crews.values().forEach(c -> list.add(c.save()));
        tag.put("crews", list);
        return tag;
    }
}
