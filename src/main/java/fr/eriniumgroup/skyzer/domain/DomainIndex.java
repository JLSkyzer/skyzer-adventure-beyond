package fr.eriniumgroup.skyzer.domain;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Domaine d'un chunk, en lecture directe : instantané republié à chaque changement de forme, lisible de tout fil. */
public final class DomainIndex {

    private record Snapshot(Map<ResourceKey<Level>, Long2ObjectMap<Domain>> chunks, Map<UUID, Domain> byId) {}

    private static final Snapshot EMPTY = new Snapshot(Map.of(), Map.of());
    private static volatile Snapshot current = EMPTY;
    /** Données illisibles sans copie saine : rien ne se construit plus, sauf par le staff (E9.2). */
    private static volatile boolean locked;
    private static volatile int revision;
    /** Une Parcelle prise quelque part : deux blocs voisins peuvent alors avoir deux maîtres. */
    private static volatile boolean tenants;

    private DomainIndex() {}

    static void rebuild(Iterable<Domain> domains, boolean lock) {
        Map<ResourceKey<Level>, Long2ObjectMap<Domain>> m = new HashMap<>();
        Map<UUID, Domain> ids = new HashMap<>();
        boolean held = false;
        for (Domain d : domains) {
            d.publish();
            held |= d.hasTenants();
            Long2ObjectMap<Domain> dim = m.computeIfAbsent(d.dim(), k -> new Long2ObjectOpenHashMap<>());
            d.chunks().forEach(c -> dim.put((long) c, d));
            ids.put(d.id(), d);
        }
        current = new Snapshot(m, ids);
        locked = lock;
        tenants = held;
        revision++;
    }

    static void clear() {
        current = EMPTY;
        locked = false;
        tenants = false;
    }

    /** Change à chaque modification d'un Domaine : qui n'a pas bougé n'a rien à recalculer. */
    public static int revision() {
        return revision;
    }

    public static boolean locked() {
        return locked;
    }

    /** Aucun Domaine nulle part : les gardes n'ont rien à faire. */
    public static boolean isEmpty() {
        return current.byId().isEmpty() && !locked;
    }

    @Nullable
    public static Domain at(ResourceKey<Level> dim, int chunkX, int chunkZ) {
        Long2ObjectMap<Domain> m = current.chunks().get(dim);
        return m == null ? null : m.get(ChunkPos.asLong(chunkX, chunkZ));
    }

    @Nullable
    public static Domain at(ResourceKey<Level> dim, BlockPos pos) {
        return at(dim, pos.getX() >> 4, pos.getZ() >> 4);
    }

    public static boolean tenants() {
        return tenants;
    }

    /** Maître de cet endroit : l'occupant de la Parcelle, sinon le propriétaire du Domaine ; {@code null} : terre libre. */
    @Nullable
    public static DomainOwner ownerAt(ResourceKey<Level> dim, BlockPos pos) {
        Domain d = at(dim, pos);
        Plot p = d == null || !tenants ? null : d.tenancy(pos);
        return d == null ? null : p == null || p.holder() == null ? d.owner() : DomainOwner.player(p.holder());
    }

    @Nullable
    public static Domain byId(UUID id) {
        return current.byId().get(id);
    }
}
