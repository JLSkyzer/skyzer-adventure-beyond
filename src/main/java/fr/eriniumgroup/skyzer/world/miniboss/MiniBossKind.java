package fr.eriniumgroup.skyzer.world.miniboss;

import org.jetbrains.annotations.Nullable;

/** Les trois mini-boss ; {@link #fragment()} est l'index dans la collection {@code echos_errants}. */
public enum MiniBossKind {

    RUPTURE_BRAMBLE("rupture_bramble"),
    ROGUE_AUTOMATON("rogue_automaton"),
    RUPTURE_HERALD("rupture_herald");

    private final String id;

    MiniBossKind(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public int fragment() {
        return ordinal();
    }

    @Nullable
    public static MiniBossKind byId(String id) {
        for (MiniBossKind k : values()) {
            if (k.id.equals(id)) {
                return k;
            }
        }
        return null;
    }
}
