package fr.eriniumgroup.skyzer.world.guardian.arena;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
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
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Arènes connues (une par cœur posé) et premières victoires de chaque joueur contre chaque Gardien. Cohérente à tout
 * instant : chaque changement marque la donnée à écrire.
 */
public final class ArenaRegistry extends SavedData {

    public record ArenaInfo(ResourceKey<Level> dim, BlockPos pos, SkyzerOrder order, ArenaState state,
                            long cooldownUntil) {
    }

    /** Première victoire d'un joueur. */
    public record Victory(UUID player, String name, long epochMillis) {
    }

    private final Map<GlobalPos, ArenaInfo> arenas = new LinkedHashMap<>();
    private final Map<SkyzerOrder, Map<UUID, Victory>> victories = new EnumMap<>(SkyzerOrder.class);

    public static ArenaRegistry get(MinecraftServer server) {
        return SkyzerData.get(server, "arenas", ArenaRegistry::load, ArenaRegistry::new);
    }

    public void register(ArenaInfo info) {
        arenas.put(GlobalPos.of(info.dim(), info.pos().immutable()), info);
        setDirty();
        ArenaGuard.publish(arenas.values());
    }

    public Optional<ArenaInfo> get(ResourceKey<Level> dim, BlockPos pos) {
        return Optional.ofNullable(arenas.get(GlobalPos.of(dim, pos)));
    }

    public void remove(ResourceKey<Level> dim, BlockPos pos) {
        if (arenas.remove(GlobalPos.of(dim, pos)) != null) {
            setDirty();
            ArenaGuard.publish(arenas.values());
        }
    }

    public List<ArenaInfo> all() {
        return List.copyOf(arenas.values());
    }

    public void setState(ResourceKey<Level> dim, BlockPos pos, ArenaState state, long cooldownUntil) {
        GlobalPos key = GlobalPos.of(dim, pos);
        ArenaInfo old = arenas.get(key);
        if (old != null && (old.state() != state || old.cooldownUntil() != cooldownUntil)) {
            arenas.put(key, new ArenaInfo(old.dim(), old.pos(), old.order(), state, cooldownUntil));
            setDirty();
        }
    }

    /** Garde la première victoire de chaque joueur. */
    public void recordVictory(SkyzerOrder order, UUID player, String name, long epochMillis) {
        Map<UUID, Victory> m = victories.computeIfAbsent(order, k -> new LinkedHashMap<>());
        if (m.putIfAbsent(player, new Victory(player, name, epochMillis)) == null) {
            setDirty();
        }
    }

    /** Dans l'ordre chronologique. */
    public List<Victory> firstVictories(SkyzerOrder order) {
        List<Victory> out = new ArrayList<>(victories.getOrDefault(order, Map.of()).values());
        out.sort((a, b) -> Long.compare(a.epochMillis(), b.epochMillis()));
        return out;
    }

    public boolean everDefeated(SkyzerOrder order) {
        return !victories.getOrDefault(order, Map.of()).isEmpty();
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (ArenaInfo a : arenas.values()) {
            CompoundTag t = new CompoundTag();
            t.putString("Dim", a.dim().location().toString());
            t.putLong("Pos", a.pos().asLong());
            t.putString("Order", a.order().id());
            t.putString("State", a.state().name());
            t.putLong("Until", a.cooldownUntil());
            list.add(t);
        }
        tag.put("Arenas", list);
        ListTag wins = new ListTag();
        victories.forEach((order, m) -> m.values().forEach(v -> {
            CompoundTag t = new CompoundTag();
            t.putString("Order", order.id());
            t.putUUID("Player", v.player());
            t.putString("Name", v.name());
            t.putLong("At", v.epochMillis());
            wins.add(t);
        }));
        tag.put("Victories", wins);
        return tag;
    }

    public static ArenaRegistry load(CompoundTag tag) {
        ArenaRegistry r = new ArenaRegistry();
        for (Tag e : tag.getList("Arenas", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            ResourceLocation dim = ResourceLocation.tryParse(t.getString("Dim"));
            SkyzerOrder order = SkyzerOrder.byId(t.getString("Order")).orElse(null);
            if (dim == null || order == null) {
                continue;
            }
            ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, dim);
            BlockPos pos = BlockPos.of(t.getLong("Pos"));
            ArenaState state;
            try {
                state = ArenaState.valueOf(t.getString("State"));
            } catch (IllegalArgumentException ex) {
                state = ArenaState.READY;
            }
            r.arenas.put(GlobalPos.of(key, pos), new ArenaInfo(key, pos, order, state, t.getLong("Until")));
        }
        for (Tag e : tag.getList("Victories", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            SkyzerOrder.byId(t.getString("Order")).ifPresent(order -> {
                UUID id = t.getUUID("Player");
                r.victories.computeIfAbsent(order, k -> new LinkedHashMap<>())
                        .put(id, new Victory(id, t.getString("Name"), t.getLong("At")));
            });
        }
        ArenaGuard.publish(r.arenas.values());
        return r;
    }
}
