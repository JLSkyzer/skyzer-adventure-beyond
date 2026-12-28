package fr.eriniumgroup.skyzer.crew;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Un Équipage. Lecture libre sur le fil serveur ; toute écriture passe par {@link CrewService}. */
public final class Crew {

    /** Lignes gardées dans l'historique de la Caisse. */
    public static final int LEDGER_MAX = 200;
    /** 1 : les droits d'Entrepôt existent. */
    private static final int RIGHTS_VERSION = 1;

    /** Invitation envoyée ou candidature reçue. */
    public record Pending(String name, String by, long expiresAt) {}

    /** Qui a fait quoi : {@code kind} est la fin d'une clé de texte, {@code with} ses mots ; un mot en « @ » est lui-même une clé. */
    public record Act(long time, String who, String kind, List<String> with) {
        public Component text() {
            return Texts.tr("crew.ui.act." + kind, with.stream().map(w -> w.startsWith("@") ? Texts.tr(w.substring(1)) : w).toArray());
        }
    }

    /** Une ligne de la Caisse : {@code kind} est un identifiant court (dépôt, retrait, entretien…). */
    public record LedgerEntry(long time, String who, String kind, long delta, String reason) {}

    private final UUID id;
    private final long foundedAt;
    String name;
    String tag;
    Crest crest = Crest.DEFAULT;
    long renamedAt;
    boolean open;
    boolean friendlyFire;
    boolean protectAllies;
    final Map<UUID, CrewMember> members = new LinkedHashMap<>();
    final Map<CrewRank, String> rankNames = new EnumMap<>(CrewRank.class);
    final Map<CrewRank, Set<CrewRight>> rights = CrewRules.defaultRights();
    final Map<CrewRank, Long> caps = new EnumMap<>(CrewRank.class);
    final Map<UUID, Pending> invites = new LinkedHashMap<>();
    final Map<UUID, Pending> applications = new LinkedHashMap<>();
    final Set<UUID> allies = new LinkedHashSet<>();
    /** Équipages qui demandent une alliance à celui-ci. */
    final Set<UUID> allyRequests = new LinkedHashSet<>();
    /** Ce qu'un allié ne peut pas faire sur nos terres, même là où les alliés sont admis. */
    final Map<UUID, Set<DomainAction>> allyDenied = new HashMap<>();
    final Deque<LedgerEntry> ledger = new ArrayDeque<>();
    final Deque<Act> acts = new ArrayDeque<>();

    Crew(UUID id, String name, String tag, long foundedAt) {
        this.id = id;
        this.name = name;
        this.tag = tag;
        this.foundedAt = foundedAt;
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String tag() {
        return tag;
    }

    public Crest crest() {
        return crest;
    }

    public long foundedAt() {
        return foundedAt;
    }

    public long renamedAt() {
        return renamedAt;
    }

    public boolean open() {
        return open;
    }

    public boolean friendlyFire() {
        return friendlyFire;
    }

    public boolean protectAllies() {
        return protectAllies;
    }

    public Collection<CrewMember> members() {
        return Collections.unmodifiableCollection(members.values());
    }

    public Optional<CrewMember> member(UUID player) {
        return Optional.ofNullable(members.get(player));
    }

    public CrewMember captain() {
        return members.values().stream().filter(m -> m.rank == CrewRank.CAPTAIN).findFirst()
                .orElseThrow(() -> new IllegalStateException("Crew without a Captain: " + id));
    }

    /** Nom choisi par l'Équipage, ou {@code null} (nom d'origine du rang). */
    @Nullable
    public String rankName(CrewRank rank) {
        return rankNames.get(rank);
    }

    public boolean has(CrewRank rank, CrewRight right) {
        return rank == CrewRank.CAPTAIN || rights.getOrDefault(rank, Set.of()).contains(right);
    }

    public boolean can(UUID player, CrewRight right) {
        CrewMember m = members.get(player);
        return m != null && has(m.rank, right);
    }

    /** Plafond de retrait par jour du rang, en centimes, ou {@link CrewRules#UNLIMITED}. */
    public long cap(CrewRank rank) {
        return rank == CrewRank.CAPTAIN ? CrewRules.UNLIMITED : caps.getOrDefault(rank, CrewConfig.defaultCap());
    }

    public Map<UUID, Pending> invites() {
        return Collections.unmodifiableMap(invites);
    }

    public Map<UUID, Pending> applications() {
        return Collections.unmodifiableMap(applications);
    }

    public Set<UUID> allies() {
        return Collections.unmodifiableSet(allies);
    }

    public Set<UUID> allyRequests() {
        return Collections.unmodifiableSet(allyRequests);
    }

    public Map<UUID, Set<DomainAction>> allyDenied() {
        return Collections.unmodifiableMap(allyDenied);
    }

    /** Registre des actions, plus récentes d'abord. */
    public List<Act> acts() {
        return List.copyOf(acts);
    }

    void note(Act a) {
        acts.addFirst(a);
        while (acts.size() > LEDGER_MAX) {
            acts.removeLast();
        }
    }

    /** Plus récent d'abord. */
    public List<LedgerEntry> ledger() {
        return List.copyOf(ledger);
    }

    void log(LedgerEntry e) {
        ledger.addFirst(e);
        while (ledger.size() > LEDGER_MAX) {
            ledger.removeLast();
        }
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("id", id);
        t.putString("name", name);
        t.putString("tag", tag);
        t.putLong("founded", foundedAt);
        t.putLong("renamed", renamedAt);
        t.put("crest", crest.save());
        t.putBoolean("open", open);
        t.putBoolean("friendlyFire", friendlyFire);
        t.putBoolean("protectAllies", protectAllies);
        ListTag list = new ListTag();
        members.values().forEach(m -> list.add(m.save()));
        t.put("members", list);
        CompoundTag names = new CompoundTag();
        rankNames.forEach((r, n) -> names.putString(r.id(), n));
        t.put("rankNames", names);
        CompoundTag table = new CompoundTag();
        rights.forEach((r, set) -> {
            int bits = 0;
            for (CrewRight right : set) {
                bits |= 1 << right.ordinal();
            }
            table.putInt(r.id(), bits);
        });
        t.put("rights", table);
        t.putInt("rightsVersion", RIGHTS_VERSION);
        CompoundTag limits = new CompoundTag();
        caps.forEach((r, c) -> limits.putLong(r.id(), c));
        t.put("caps", limits);
        t.put("invites", savePending(invites));
        t.put("applications", savePending(applications));
        t.put("allies", saveIds(allies));
        t.put("allyRequests", saveIds(allyRequests));
        ListTag lines = new ListTag();
        for (LedgerEntry e : ledger) {
            CompoundTag l = new CompoundTag();
            l.putLong("time", e.time());
            l.putString("who", e.who());
            l.putString("kind", e.kind());
            l.putLong("delta", e.delta());
            l.putString("reason", e.reason());
            lines.add(l);
        }
        t.put("ledger", lines);
        ListTag register = new ListTag();
        for (Act a : acts) {
            CompoundTag l = new CompoundTag();
            l.putLong("time", a.time());
            l.putString("who", a.who());
            l.putString("kind", a.kind());
            ListTag words = new ListTag();
            a.with().forEach(w -> words.add(StringTag.valueOf(w)));
            l.put("with", words);
            register.add(l);
        }
        t.put("acts", register);
        ListTag denied = new ListTag();
        allyDenied.forEach((ally, set) -> {
            CompoundTag l = new CompoundTag();
            l.putUUID("ally", ally);
            l.putString("actions", String.join(",", set.stream().map(DomainAction::id).toList()));
            denied.add(l);
        });
        t.put("allyDenied", denied);
        return t;
    }

    /** {@code null} si l'entrée est inutilisable (aucun membre). */
    @Nullable
    static Crew load(CompoundTag t) {
        Crew c = new Crew(t.getUUID("id"), t.getString("name"), t.getString("tag"), t.getLong("founded"));
        c.renamedAt = t.getLong("renamed");
        c.crest = Crest.load(t.getCompound("crest"));
        c.open = t.getBoolean("open");
        c.friendlyFire = t.getBoolean("friendlyFire");
        c.protectAllies = t.getBoolean("protectAllies");
        for (Tag m : t.getList("members", Tag.TAG_COMPOUND)) {
            CrewMember member = CrewMember.load((CompoundTag) m);
            c.members.put(member.id(), member);
        }
        if (c.members.isEmpty()) {
            return null;
        }
        // un Équipage a toujours un et un seul Capitaine, même après une donnée abîmée
        List<CrewMember> captains = c.members.values().stream().filter(m -> m.rank == CrewRank.CAPTAIN).toList();
        captains.stream().skip(1).forEach(m -> m.rank = CrewRank.SECOND);
        if (captains.isEmpty()) {
            CrewRules.successor(c.members.values()).orElse(c.members.values().iterator().next()).rank = CrewRank.CAPTAIN;
        }
        for (CrewRank r : CrewRank.values()) {
            if (t.getCompound("rankNames").contains(r.id())) {
                c.rankNames.put(r, t.getCompound("rankNames").getString(r.id()));
            }
            if (r != CrewRank.CAPTAIN && t.getCompound("rights").contains(r.id())) {
                int bits = t.getCompound("rights").getInt(r.id());
                Set<CrewRight> set = EnumSet.noneOf(CrewRight.class);
                for (CrewRight right : CrewRight.values()) {
                    if ((bits & 1 << right.ordinal()) != 0) {
                        set.add(right);
                    }
                }
                if (t.getInt("rightsVersion") < RIGHTS_VERSION) { // enregistré avant l'Entrepôt : ses droits de départ
                    c.rights.get(r).stream().filter(CrewRight.WAREHOUSE::contains).forEach(set::add);
                }
                c.rights.put(r, set);
            }
            if (t.getCompound("caps").contains(r.id())) {
                c.caps.put(r, t.getCompound("caps").getLong(r.id()));
            }
        }
        loadPending(t.getList("invites", Tag.TAG_COMPOUND), c.invites);
        loadPending(t.getList("applications", Tag.TAG_COMPOUND), c.applications);
        t.getList("allies", Tag.TAG_INT_ARRAY).forEach(u -> c.allies.add(NbtUtils.loadUUID(u)));
        t.getList("allyRequests", Tag.TAG_INT_ARRAY).forEach(u -> c.allyRequests.add(NbtUtils.loadUUID(u)));
        for (Tag l : t.getList("ledger", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) l;
            c.ledger.addLast(new LedgerEntry(e.getLong("time"), e.getString("who"), e.getString("kind"), e.getLong("delta"), e.getString("reason")));
        }
        for (Tag l : t.getList("acts", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) l;
            c.acts.addLast(new Act(e.getLong("time"), e.getString("who"), e.getString("kind"),
                    e.getList("with", Tag.TAG_STRING).stream().map(Tag::getAsString).toList()));
        }
        for (Tag l : t.getList("allyDenied", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) l;
            Set<DomainAction> set = EnumSet.noneOf(DomainAction.class);
            for (String s : e.getString("actions").split(",")) {
                if (DomainAction.byId(s) != null) {
                    set.add(DomainAction.byId(s));
                }
            }
            c.allyDenied.put(e.getUUID("ally"), set);
        }
        return c;
    }

    private static ListTag savePending(Map<UUID, Pending> m) {
        ListTag list = new ListTag();
        m.forEach((id, p) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", id);
            t.putString("name", p.name());
            t.putString("by", p.by());
            t.putLong("expires", p.expiresAt());
            list.add(t);
        });
        return list;
    }

    private static void loadPending(ListTag list, Map<UUID, Pending> into) {
        for (Tag x : list) {
            CompoundTag t = (CompoundTag) x;
            into.put(t.getUUID("id"), new Pending(t.getString("name"), t.getString("by"), t.getLong("expires")));
        }
    }

    private static ListTag saveIds(Set<UUID> ids) {
        ListTag list = new ListTag();
        ids.forEach(u -> list.add(NbtUtils.createUUID(u)));
        return list;
    }
}
