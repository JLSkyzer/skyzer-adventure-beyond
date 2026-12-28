package fr.eriniumgroup.skyzer.crew;

import fr.eriniumgroup.skyzer.domain.DomainAction;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Instantané immuable, lisible de n'importe quel fil (tourelles, SecurityCraft, affichage). */
public final class CrewIndex {

    public record Info(UUID id, String name, String tag, int color, boolean friendlyFire, boolean protectAllies, Set<UUID> allies,
                       Map<UUID, Set<DomainAction>> denied) {
        /** Cet allié est-il privé de cela sur nos terres ? */
        public boolean denies(@Nullable UUID ally, DomainAction action) {
            return ally != null && denied.getOrDefault(ally, Set.of()).contains(action);
        }
    }

    private record Seat(CrewRank rank, Set<CrewRight> rights) {}

    private record Snapshot(Map<UUID, Info> byPlayer, Map<UUID, Seat> seats, Map<UUID, Info> byId) {}

    private static volatile Snapshot current = new Snapshot(Map.of(), Map.of(), Map.of());

    private CrewIndex() {}

    static void rebuild(Iterable<Crew> crews) {
        Map<UUID, Info> m = new HashMap<>();
        Map<UUID, Seat> seats = new HashMap<>();
        Map<UUID, Info> ids = new HashMap<>();
        for (Crew c : crews) {
            Info info = new Info(c.id(), c.name(), c.tag(), c.crest().textColor(), c.friendlyFire(), c.protectAllies(), Set.copyOf(c.allies()),
                    c.allyDenied().entrySet().stream().collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, e -> Set.copyOf(e.getValue()))));
            ids.put(c.id(), info);
            c.members().forEach(x -> {
                m.put(x.id(), info);
                Set<CrewRight> rights = EnumSet.noneOf(CrewRight.class);
                for (CrewRight r : CrewRight.values()) {
                    if (c.has(x.rank(), r)) {
                        rights.add(r);
                    }
                }
                seats.put(x.id(), new Seat(x.rank(), rights));
            });
        }
        current = new Snapshot(Map.copyOf(m), Map.copyOf(seats), Map.copyOf(ids));
    }

    static void clear() {
        current = new Snapshot(Map.of(), Map.of(), Map.of());
    }

    /** Droit de ce joueur dans son Équipage ; faux sans Équipage. */
    public static boolean can(UUID player, CrewRight right) {
        Seat s = current.seats().get(player);
        return s != null && s.rights().contains(right);
    }

    @Nullable
    public static Info byId(UUID crew) {
        return current.byId().get(crew);
    }

    @Nullable
    public static CrewRank rankOf(UUID player) {
        Seat s = current.seats().get(player);
        return s == null ? null : s.rank();
    }

    @Nullable
    public static Info of(UUID player) {
        return current.byPlayer().get(player);
    }

    @Nullable
    public static UUID crewOf(UUID player) {
        Info i = of(player);
        return i == null ? null : i.id();
    }

    public static boolean sameCrew(UUID a, UUID b) {
        Info i = of(a);
        Info j = of(b);
        return i != null && j != null && i.id().equals(j.id());
    }

    public static boolean allied(UUID a, UUID b) {
        Info i = of(a);
        Info j = of(b);
        return i != null && j != null && i.allies().contains(j.id());
    }

    /** Vrai si {@code a} ne doit pas pouvoir blesser {@code b} (E3.5). */
    public static boolean shielded(UUID a, UUID b) {
        if (a.equals(b)) {
            return false;
        }
        Info i = of(a);
        Info j = of(b);
        if (i == null || j == null) {
            return false;
        }
        if (i.id().equals(j.id())) {
            return !i.friendlyFire();
        }
        // entre alliés, un seul Équipage suffit à couper les tirs
        return i.allies().contains(j.id()) && (i.protectAllies() || j.protectAllies());
    }
}
