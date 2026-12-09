package fr.eriniumgroup.skyzer.spawn;

import net.minecraftforge.common.ForgeConfigSpec;

/** Section {@code spawn} du fichier serveur. */
public final class SpawnConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.IntValue CENTER_X, CENTER_Z, SEARCH_RADIUS, MAX_RELIEF, RING_WIDTH, ZONE_MARGIN, PANTHEON_WIDTH;
    public static ForgeConfigSpec.ConfigValue<String> SCHEM;

    private SpawnConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("spawn");
        ENABLED = b.comment("Faux : le spawn du mod n'est ni choisi ni posé.").define("enabled", true);
        CENTER_X = b.comment("Centre de la recherche d'emplacement.").defineInRange("centerX", 0, -10_000_000, 10_000_000);
        CENTER_Z = b.defineInRange("centerZ", 0, -10_000_000, 10_000_000);
        SCHEM = b.comment("Nom du .schem du spawn.").define("schem", "spawn_seuil_des_eveilles");
        SEARCH_RADIUS = b.comment("Rayon de recherche (blocs).").defineInRange("searchRadius", 512, 16, 5000);
        MAX_RELIEF = b.comment("Écart maximal (quantiles 10 % - 90 %) de hauteur sous l'emprise.").defineInRange("maxRelief", 12, 0, 100);
        RING_WIDTH = b.comment("Largeur de la couronne de raccord au terrain.").defineInRange("ringWidth", 24, 0, 64);
        ZONE_MARGIN = b.comment("Marge de la zone protégée autour de l'emprise.").defineInRange("zoneMargin", 32, 0, 128);
        PANTHEON_WIDTH = b.comment("Largeur du mur du Panthéon (blocs).").defineInRange("pantheonWidth", 7, 3, 15);
        b.pop();
    }

    /** Valeur effective ; la propriété système {@code skyzer.spawn.<nom>} la remplace (serveur de GameTests). */
    public static int center(boolean x) {
        Integer o = Integer.getInteger("skyzer.spawn." + (x ? "centerX" : "centerZ"));
        if (o != null) {
            return o;
        }
        return x ? CENTER_X.get() : CENTER_Z.get();
    }
}
