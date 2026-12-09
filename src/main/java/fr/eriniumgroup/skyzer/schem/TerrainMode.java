package fr.eriniumgroup.skyzer.schem;

/** Adaptation de la pose précise au terrain (tâche 5) : enterrée, remblai « barbe », encapsulée, ou aucune. */
public enum TerrainMode {
    BURIED, BEARD, ENCAPSULATED, NONE;

    /** Écrit en minuscules dans les fichiers de données. */
    public static final com.mojang.serialization.Codec<TerrainMode> CODEC = com.mojang.serialization.Codec.STRING.xmap(
            s -> valueOf(s.toUpperCase(java.util.Locale.ROOT)), m -> m.name().toLowerCase(java.util.Locale.ROOT));
}
