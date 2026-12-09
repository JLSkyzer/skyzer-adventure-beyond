package fr.eriniumgroup.skyzer.gametest;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;

/** SavedData de sonde pour tester la persistance. */
public final class ProbeData extends SavedData {
    public int counter;

    public static ProbeData load(CompoundTag tag) {
        ProbeData d = new ProbeData();
        d.counter = tag.getInt("counter");
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("counter", counter);
        return tag;
    }
}
