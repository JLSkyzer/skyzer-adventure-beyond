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
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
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

    /** Passage d'un étranger, pour le registre. */
    public record Visit(String name, long at) {}

    final UUID id;
    DomainOwner owner;
    String ownerName;
    /** Nom choisi par le propriétaire ; vide : aucun. */
    String name = "";
    /** Celui qui a apporté ce Domaine à l'Équipage : le Capitaine peut le lui rendre. */
    @Nullable
    UUID broughtBy;
    String broughtName = "";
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
    // toutes les dates qui suivent sont à l'horloge des Domaines, arrêtée avec le serveur
    /** Différent de 0 : le Domaine disparaît à cette date (dissolution d'un Équipage). */
    long endsAt;
    /** Entretien réglé jusque-là ; 0 : rien d'acheté. */
    long paidUntil;
    UpkeepRules.Stage stage = UpkeepRules.Stage.PAID;
    long lastShrink;
    /** Prévenu que la prochaine échéance ne passera pas. */
    boolean upkeepWarned;
    long lastSeen;
    int idleWarned;
    /** Le Domaine s'en va : il ne garde que ses Parcelles prises, jusqu'à {@link #evictAt}. */
    boolean closing;
    long evictAt;
    final Map<Upgrade, Integer> upgrades = new EnumMap<>(Upgrade.class);
    /** Chunks gardés chargés, dans l'ordre du choix. */
    final Set<Long> anchored = new LinkedHashSet<>();
    final Set<Long> veiled = new LinkedHashSet<>();
    String welcome = "";
    @Nullable
    BlockPos arrival;
    final Deque<Visit> visits = new ArrayDeque<>();
    final Map<UUID, Plot> plots = new LinkedHashMap<>();
    /** Parcelles prises, republiées avec l'index : seules à changer les droits. */
    private volatile Plot[] held = {};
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

    public String name() {
        return name;
    }

    @Nullable
    public UUID broughtBy() {
        return broughtBy;
    }

    public String broughtName() {
        return broughtName;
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

    /** Autorisé ici d'une façon ou d'une autre : on ne l'annonce pas comme un intrus. */
    public boolean invited(UUID player, long now) {
        Grant g = grants.get(player);
        return g != null && (g.until() == 0 || g.until() > now) || tenant(player);
    }

    /** Occupant d'une Parcelle d'ici, ou invité par lui. */
    public boolean tenant(UUID player) {
        for (Plot p : held) {
            if (p.allows(player, DomainAction.INTERACT)) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    public Lock lockAt(BlockPos pos) {
        return locks.get(pos.asLong());
    }

    public Map<Long, Lock> locks() {
        return Collections.unmodifiableMap(locks);
    }

    // ---------------------------------------------------------------- vie du Domaine

    public long paidUntil() {
        return paidUntil;
    }

    public UpkeepRules.Stage stage() {
        return stage;
    }

    /** Entretien en retard de plus de sept jours : améliorations en pause, plus d'extension. */
    public boolean suspended() {
        return stage.compareTo(UpkeepRules.Stage.SUSPENDED) >= 0;
    }

    public boolean closing() {
        return closing;
    }

    public long evictAt() {
        return evictAt;
    }

    /** Niveau acheté. */
    public int level(Upgrade u) {
        return upgrades.getOrDefault(u, 0);
    }

    /** Niveau qui agit en ce moment. */
    public int active(Upgrade u) {
        return suspended() || closing ? 0 : level(u);
    }

    public Set<Long> anchored() {
        return Collections.unmodifiableSet(anchored);
    }

    public Set<Long> veiled() {
        return Collections.unmodifiableSet(veiled);
    }

    public String welcome() {
        return welcome;
    }

    @Nullable
    public BlockPos arrival() {
        return arrival;
    }

    public List<Visit> visits() {
        return List.copyOf(visits);
    }

    public Map<UUID, Plot> plots() {
        return Collections.unmodifiableMap(plots);
    }

    void publish() {
        held = plots.values().stream().filter(Plot::held).toArray(Plot[]::new);
    }

    /** Une Parcelle au moins est louée ou vendue. */
    public boolean hasTenants() {
        return held.length > 0;
    }

    /** Parcelle prise à cet endroit : ses occupants y ont tous les droits, le Domaine aucun. */
    @Nullable
    public Plot tenancy(BlockPos pos) {
        for (Plot p : held) {
            if (p.contains(pos)) {
                return p;
            }
        }
        return null;
    }

    /** Parcelle à cet endroit, prise ou non. */
    @Nullable
    public Plot plotAt(BlockPos pos) {
        return plots.values().stream().filter(p -> p.contains(pos)).findFirst().orElse(null);
    }

    boolean heldPlotIn(long chunk) {
        return Arrays.stream(held).anyMatch(p -> p.held() && p.chunks().contains(chunk));
    }

    /** Après une perte de chunks : plus rien ne vise l'extérieur. */
    void dropOutside() {
        locks.keySet().removeIf(l -> !contains(chunkOf(BlockPos.of(l))));
        anchored.removeIf(c -> !contains(c));
        veiled.removeIf(c -> !contains(c));
        if (arrival != null && !contains(chunkOf(arrival))) {
            arrival = null;
        }
        plots.values().removeIf(p -> !p.held() && !p.chunks().stream().allMatch(this::contains));
    }

    private static long chunkOf(BlockPos pos) {
        return ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
    }

    // ---------------------------------------------------------------- sauvegarde

    CompoundTag save() {
        CompoundTag t = extra.copy();
        t.putUUID("id", id);
        t.putBoolean("crew", owner.crew());
        t.putUUID("owner", owner.id());
        t.putString("ownerName", ownerName);
        t.putString("name", name);
        t.remove("broughtBy");
        if (broughtBy != null) {
            t.putUUID("broughtBy", broughtBy);
            t.putString("broughtName", broughtName);
        }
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
        t.putLong("paidUntil", paidUntil);
        t.putString("stage", stage.name());
        t.putLong("lastShrink", lastShrink);
        t.putBoolean("upkeepWarned", upkeepWarned);
        t.putLong("lastSeen", lastSeen);
        t.putInt("idleWarned", idleWarned);
        t.putBoolean("closing", closing);
        t.putLong("evictAt", evictAt);
        CompoundTag up = new CompoundTag();
        upgrades.forEach((u, n) -> up.putInt(u.id(), n));
        t.put("upgrades", up);
        t.putLongArray("anchored", anchored.stream().mapToLong(Long::longValue).toArray());
        t.putLongArray("veiled", veiled.stream().mapToLong(Long::longValue).toArray());
        t.putString("welcome", welcome);
        t.remove("arrival");
        if (arrival != null) {
            t.putLong("arrival", arrival.asLong());
        }
        ListTag v = new ListTag();
        visits.forEach(x -> {
            CompoundTag e = new CompoundTag();
            e.putString("name", x.name());
            e.putLong("at", x.at());
            v.add(e);
        });
        t.put("visits", v);
        ListTag pl = new ListTag();
        plots.values().forEach(x -> pl.add(x.save()));
        t.put("plots", pl);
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
        d.name = t.getString("name");
        d.broughtBy = t.hasUUID("broughtBy") ? t.getUUID("broughtBy") : null;
        d.broughtName = t.getString("broughtName");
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
        d.paidUntil = t.getLong("paidUntil");
        for (UpkeepRules.Stage x : UpkeepRules.Stage.values()) {
            if (x.name().equals(t.getString("stage"))) {
                d.stage = x;
            }
        }
        d.lastShrink = t.getLong("lastShrink");
        d.upkeepWarned = t.getBoolean("upkeepWarned");
        d.lastSeen = t.getLong("lastSeen");
        d.idleWarned = t.getInt("idleWarned");
        d.closing = t.getBoolean("closing");
        d.evictAt = t.getLong("evictAt");
        for (Upgrade u : Upgrade.values()) {
            int n = Math.min(u.max(), t.getCompound("upgrades").getInt(u.id()));
            if (n > 0) {
                d.upgrades.put(u, n);
            }
        }
        Arrays.stream(t.getLongArray("anchored")).filter(d::contains).forEach(d.anchored::add);
        Arrays.stream(t.getLongArray("veiled")).filter(d::contains).forEach(d.veiled::add);
        d.welcome = t.getString("welcome");
        d.arrival = t.contains("arrival") ? BlockPos.of(t.getLong("arrival")) : null;
        for (Tag raw : t.getList("visits", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) raw;
            d.visits.addLast(new Visit(e.getString("name"), e.getLong("at")));
        }
        for (Tag raw : t.getList("plots", Tag.TAG_COMPOUND)) {
            Plot p = Plot.load((CompoundTag) raw);
            if (p == null) {
                return null; // une Parcelle louée ne se perd pas en silence
            }
            d.plots.put(p.id(), p);
        }
        d.publish();
        return d;
    }
}
