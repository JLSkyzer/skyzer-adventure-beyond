package fr.eriniumgroup.skyzer.domain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Un Domaine. Modifié par {@link DomainService} seulement ; lisible de partout. */
public final class Domain {

    /** Autorisation nominative ; {@code until} = 0 : sans fin. */
    public record Grant(String name, Set<DomainAction> actions, long until) {

        public boolean covers(DomainAction action, long now) {
            return actions.contains(action) && (until == 0 || until > now);
        }
    }

    /** Verrou d'un conteneur : un rang minimal, ou une seule personne. */
    public record Lock(@Nullable UUID player, String name, @Nullable String rank) {}

    final UUID id;
    DomainOwner owner;
    String ownerName;
    final ResourceKey<Level> dim;
    final BlockPos beacon;
    boolean outpost;
    final long createdAt;
    private final Set<Long> core;
    /** Chunks achetés, dans l'ordre, avec le prix payé. */
    final Map<Long, Long> bought = new LinkedHashMap<>();
    final Map<DomainAction, AccessLevel> levels = new EnumMap<>(DomainAction.class);
    final Map<UUID, Grant> grants = new LinkedHashMap<>();
    final Map<Long, Lock> locks = new LinkedHashMap<>();
    boolean visible = true;
    /** Différent de 0 : le Domaine disparaît à cette date (dissolution d'un Équipage). */
    long endsAt;
    /** Champs inconnus de cette version, réécrits tels quels. */
    final CompoundTag extra;

    Domain(UUID id, DomainOwner owner, String ownerName, ResourceKey<Level> dim, BlockPos beacon, boolean outpost, long createdAt, CompoundTag extra) {
        this.id = id;
        this.owner = owner;
        this.ownerName = ownerName;
        this.dim = dim;
        this.beacon = beacon.immutable();
        this.outpost = outpost;
        this.createdAt = createdAt;
        this.extra = extra;
        this.core = Collections.unmodifiableSet(DomainRules.core(beacon.getX() >> 4, beacon.getZ() >> 4));
        resetLevels();
    }

    /** Au départ, un Équipage s'ouvre à ses membres ; un Domaine personnel reste personnel. */
    void resetLevels() {
        for (DomainAction a : DomainAction.values()) {
            levels.put(a, owner.crew() ? AccessLevel.MEMBERS : AccessLevel.NOBODY);
        }
    }

    public UUID id() {
        return id;
    }

    public DomainOwner owner() {
        return owner;
    }

    /** Nom du joueur ou de l'Équipage, tel que connu la dernière fois. */
    public String ownerName() {
        return ownerName;
    }

    public ResourceKey<Level> dim() {
        return dim;
    }

    public BlockPos beacon() {
        return beacon;
    }

    public long beaconChunk() {
        return ChunkPos.asLong(beacon.getX() >> 4, beacon.getZ() >> 4);
    }

    public boolean outpost() {
        return outpost;
    }

    public boolean visible() {
        return visible;
    }

    public long endsAt() {
        return endsAt;
    }

    public Set<Long> core() {
        return core;
    }

    public Map<Long, Long> bought() {
        return Collections.unmodifiableMap(bought);
    }

    public Set<Long> chunks() {
        Set<Long> all = new LinkedHashSet<>(core);
        all.addAll(bought.keySet());
        return all;
    }

    public int size() {
        return core.size() + bought.size();
    }

    public boolean contains(long chunk) {
        return core.contains(chunk) || bought.containsKey(chunk);
    }

    public AccessLevel level(DomainAction action) {
        return levels.get(action);
    }

    public Map<UUID, Grant> grants() {
        return Collections.unmodifiableMap(grants);
    }

    public boolean granted(UUID player, DomainAction action, long now) {
        Grant g = grants.get(player);
        return g != null && g.covers(action, now);
    }

    @Nullable
    public Lock lockAt(BlockPos pos) {
        return locks.get(pos.asLong());
    }

    public Map<Long, Lock> locks() {
        return Collections.unmodifiableMap(locks);
    }

    // ---------------------------------------------------------------- sauvegarde

    CompoundTag save() {
        CompoundTag t = extra.copy();
        t.putUUID("id", id);
        t.putBoolean("crew", owner.crew());
        t.putUUID("owner", owner.id());
        t.putString("ownerName", ownerName);
        t.putString("dim", dim.location().toString());
        t.putLong("beacon", beacon.asLong());
        t.putBoolean("outpost", outpost);
        t.putLong("created", createdAt);
        t.putBoolean("visible", visible);
        t.putLong("endsAt", endsAt);
        t.putLongArray("bought", bought.keySet().stream().mapToLong(Long::longValue).toArray());
        t.putLongArray("paid", bought.values().stream().mapToLong(Long::longValue).toArray());
        CompoundTag l = new CompoundTag();
        levels.forEach((a, v) -> l.putString(a.id(), v.id()));
        t.put("levels", l);
        ListTag g = new ListTag();
        grants.forEach((p, x) -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("player", p);
            e.putString("name", x.name());
            e.putLong("until", x.until());
            e.putString("actions", String.join(",", x.actions().stream().map(DomainAction::id).toList()));
            g.add(e);
        });
        t.put("grants", g);
        ListTag k = new ListTag();
        locks.forEach((pos, x) -> {
            CompoundTag e = new CompoundTag();
            e.putLong("pos", pos);
            if (x.player() != null) {
                e.putUUID("player", x.player());
            }
            e.putString("name", x.name());
            if (x.rank() != null) {
                e.putString("rank", x.rank());
            }
            k.add(e);
        });
        t.put("locks", k);
        return t;
    }

    /** {@code null} si l'entrée n'a pas de quoi protéger quoi que ce soit : l'appelant la garde telle quelle. */
    @Nullable
    static Domain load(CompoundTag t) {
        ResourceLocation dim = ResourceLocation.tryParse(t.getString("dim"));
        if (!t.hasUUID("id") || !t.hasUUID("owner") || dim == null || !t.contains("beacon", Tag.TAG_LONG)) {
            return null;
        }
        long[] chunks = t.getLongArray("bought"), paid = t.getLongArray("paid");
        if (chunks.length != paid.length) {
            return null;
        }
        Domain d = new Domain(t.getUUID("id"), new DomainOwner(t.getBoolean("crew"), t.getUUID("owner")), t.getString("ownerName"),
                ResourceKey.create(Registries.DIMENSION, dim), BlockPos.of(t.getLong("beacon")), t.getBoolean("outpost"), t.getLong("created"), t.copy());
        d.visible = !t.contains("visible") || t.getBoolean("visible");
        d.endsAt = t.getLong("endsAt");
        for (int i = 0; i < chunks.length; i++) {
            d.bought.put(chunks[i], paid[i]);
        }
        CompoundTag l = t.getCompound("levels");
        for (DomainAction a : DomainAction.values()) {
            AccessLevel v = AccessLevel.byId(l.getString(a.id()));
            if (v != null) {
                d.levels.put(a, v);
            }
        }
        for (Tag raw : t.getList("grants", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) raw;
            Set<DomainAction> actions = EnumSet.noneOf(DomainAction.class);
            for (String s : e.getString("actions").split(",")) {
                DomainAction a = DomainAction.byId(s);
                if (a != null) {
                    actions.add(a);
                }
            }
            if (e.hasUUID("player")) {
                d.grants.put(e.getUUID("player"), new Grant(e.getString("name"), Set.copyOf(actions), e.getLong("until")));
            }
        }
        for (Tag raw : t.getList("locks", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) raw;
            d.locks.put(e.getLong("pos"), new Lock(e.hasUUID("player") ? e.getUUID("player") : null, e.getString("name"),
                    e.contains("rank") ? e.getString("rank") : null));
        }
        return d;
    }
}
