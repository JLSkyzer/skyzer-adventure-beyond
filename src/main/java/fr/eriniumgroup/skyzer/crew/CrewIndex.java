package fr.eriniumgroup.skyzer.crew;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Instantané immuable, lisible de n'importe quel fil (tourelles, SecurityCraft, affichage). */
public final class CrewIndex {

    public record Info(UUID id, String name, String tag, int color, boolean friendlyFire, boolean protectAllies, Set<UUID> allies) {}

    private record Snapshot(Map<UUID, Info> byPlayer) {}

    private static volatile Snapshot current = new Snapshot(Map.of());

    private CrewIndex() {}

    static void rebuild(Iterable<Crew> crews) {
        Map<UUID, Info> m = new HashMap<>();
        for (Crew c : crews) {
            Info info = new Info(c.id(), c.name(), c.tag(), c.crest().primaryRgb(), c.friendlyFire(), c.protectAllies(), Set.copyOf(c.allies()));
            c.members().forEach(x -> m.put(x.id(), info));
        }
        current = new Snapshot(Map.copyOf(m));
    }

    static void clear() {
        current = new Snapshot(Map.of());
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
