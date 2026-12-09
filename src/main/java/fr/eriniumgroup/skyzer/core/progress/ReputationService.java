package fr.eriniumgroup.skyzer.core.progress;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.common.MinecraftForge;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Réputation de chaque joueur auprès de chaque Ordre (SavedData « reputation »). */
public final class ReputationService extends SavedData {

    private final Map<UUID, Map<SkyzerOrder, Long>> values = new HashMap<>();

    public static ReputationService get(MinecraftServer server) {
        return SkyzerData.get(server, "reputation", ReputationService::load, ReputationService::new);
    }

    public long get(UUID player, SkyzerOrder o) {
        return values.getOrDefault(player, Map.of()).getOrDefault(o, 0L);
    }

    public void add(UUID player, SkyzerOrder o, long delta, String reason) {
        long old = get(player, o);
        long next = ReputationMath.addClamped(old, delta);
        if (next == old) {
            return;
        }
        values.computeIfAbsent(player, k -> new EnumMap<>(SkyzerOrder.class)).put(o, next);
        setDirty();
        MinecraftForge.EVENT_BUS.post(new ReputationChangedEvent(player, o, old, next, reason));
    }

    public int tier(UUID player, SkyzerOrder o) {
        return ReputationTiers.tierOf(get(player, o), ReputationTiers.thresholds(o));
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag all = new CompoundTag();
        for (Map.Entry<UUID, Map<SkyzerOrder, Long>> e : values.entrySet()) {
            CompoundTag p = new CompoundTag();
            e.getValue().forEach((o, v) -> p.putLong(o.id(), v));
            all.put(e.getKey().toString(), p);
        }
        tag.put("Players", all);
        return tag;
    }

    public static ReputationService load(CompoundTag tag) {
        ReputationService s = new ReputationService();
        CompoundTag all = tag.getCompound("Players");
        for (String key : all.getAllKeys()) {
            CompoundTag p = all.getCompound(key);
            Map<SkyzerOrder, Long> m = new EnumMap<>(SkyzerOrder.class);
            for (SkyzerOrder o : SkyzerOrder.values()) {
                if (p.contains(o.id())) {
                    m.put(o, p.getLong(o.id()));
                }
            }
            s.values.put(UUID.fromString(key), m);
        }
        return s;
    }
}
