package fr.eriniumgroup.skyzer.space.event;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Date du prochain démarrage seulement : cohérente à tout instant. */
public final class MeteorData extends SavedData {

    private long nextStart;

    public static MeteorData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(tag -> {
            MeteorData d = new MeteorData();
            d.nextStart = tag.getLong("NextStart");
            return d;
        }, MeteorData::new, "skyzer_beyond_space_events");
    }

    public long nextStart() {
        return nextStart;
    }

    public void setNextStart(long tick) {
        nextStart = tick;
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLong("NextStart", nextStart);
        return tag;
    }
}
