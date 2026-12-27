package fr.eriniumgroup.skyzer.warehouse.port;

/** Quand un Importeur ou un Exporteur travaille. */
public enum PortMode {
    ALWAYS, WITH_SIGNAL, WITHOUT_SIGNAL;

    public boolean runs(boolean powered) {
        return this == ALWAYS || powered == (this == WITH_SIGNAL);
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public static PortMode at(int i) {
        return values()[Math.floorMod(i, values().length)];
    }
}
