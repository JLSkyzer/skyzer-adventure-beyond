package fr.eriniumgroup.skyzer.warehouse.port;

/** Ce qu'un Importeur ou un Exporteur raconte à celui qui l'ouvre. */
public enum PortState {
    OK,
    /** Aucun inventaire de ce côté. */
    NO_INVENTORY,
    /** L'inventaire est à quelqu'un d'autre. */
    FOREIGN,
    /** Le signal de redstone l'arrête. */
    PAUSED,
    /** Exporteur sans objet choisi. */
    NO_FILTER,
    /** Un Importeur reprend ici ce que l'Exporteur y mettrait. */
    LOOP,
    /** L'inventaire collé est plein. */
    BLOCKED,
    /** L'Importeur a de quoi ranger, mais plus aucun rack n'a de place. */
    FULL;

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
