package fr.eriniumgroup.skyzer.world.miniboss;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Mini-boss en vie et derniers éveils par joueur. Un mini-boss absent d'ici est retiré à son rechargement. */
public final class MiniBossRegistry extends SavedData {

    private static final String NAME = "minibosses";
    /** Entrées de délai gardées au plus (les plus anciennes sortent). */
    private static final int MAX_COOLDOWNS = 4096;

    public record Active(UUID entity, MiniBossKind kind, ResourceKey<Level> dim, BlockPos pos, long spawnTick) {

        public Active at(BlockPos where) {
            return new Active(entity, kind, dim, where.immutable(), spawnTick);
        }
    }

    private final Map<UUID, Active> active = new LinkedHashMap<>();
    private final Map<UUID, Long> lastSpawn = new LinkedHashMap<>();

    public static MiniBossRegistry get(MinecraftServer server) {
        return SkyzerData.get(server, NAME, MiniBossRegistry::load, MiniBossRegistry::new);
    }

    public List<Active> active() {
        return new ArrayList<>(active.values());
    }

    public boolean contains(UUID entity) {
        return active.containsKey(entity);
    }

    public void add(Active a) {
        active.put(a.entity(), a);
        setDirty();
    }

    public void move(UUID entity, BlockPos pos) {
        Active a = active.get(entity);
        if (a != null && !a.pos().equals(pos)) {
            active.put(entity, a.at(pos));
            setDirty();
        }
    }

    public void remove(UUID entity) {
        if (active.remove(entity) != null) {
            setDirty();
        }
    }

    /** Dernier éveil près de ce joueur, ou {@code null}. */
    public Long lastSpawnFor(UUID player) {
        return lastSpawn.get(player);
    }

    public void setLastSpawnFor(UUID player, long gameTime) {
        lastSpawn.remove(player);
        lastSpawn.put(player, gameTime);
        while (lastSpawn.size() > MAX_COOLDOWNS) {
            lastSpawn.remove(lastSpawn.keySet().iterator().next());
        }
        setDirty();
    }

    public void purgeOlderThan(long gameTime, long maxLifetime) {
        if (active.values().removeIf(a -> gameTime - a.spawnTick() > maxLifetime)) {
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Active a : active.values()) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", a.entity());
            t.putString("kind", a.kind().id());
            t.putString("dim", a.dim().location().toString());
            t.putLong("pos", a.pos().asLong());
            t.putLong("tick", a.spawnTick());
            list.add(t);
        }
        tag.put("active", list);
        ListTag cooldowns = new ListTag();
        lastSpawn.forEach((id, time) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", id);
            t.putLong("tick", time);
            cooldowns.add(t);
        });
        tag.put("cooldowns", cooldowns);
        return tag;
    }

    private static MiniBossRegistry load(CompoundTag tag) {
        MiniBossRegistry out = new MiniBossRegistry();
        for (Tag entry : tag.getList("active", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) entry;
            MiniBossKind kind = MiniBossKind.byId(t.getString("kind"));
            ResourceLocation dim = ResourceLocation.tryParse(t.getString("dim"));
            if (kind != null && dim != null && t.hasUUID("id")) {
                out.active.put(t.getUUID("id"), new Active(t.getUUID("id"), kind,
                        ResourceKey.create(Registries.DIMENSION, dim), BlockPos.of(t.getLong("pos")),
                        t.getLong("tick")));
            }
        }
        for (Tag entry : tag.getList("cooldowns", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) entry;
            if (t.hasUUID("id")) {
                out.lastSpawn.put(t.getUUID("id"), t.getLong("tick"));
            }
        }
        return out;
    }
}
