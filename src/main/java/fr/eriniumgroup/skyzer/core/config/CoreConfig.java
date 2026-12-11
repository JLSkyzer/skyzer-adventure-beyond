package fr.eriniumgroup.skyzer.core.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Section {@code core} du fichier serveur. Le socle ne se désactive pas : pas de clé {@code enabled}. */
public final class CoreConfig {

    /** Intervalle d'écriture par lots des journaux asynchrones (millisecondes). */
    public static ForgeConfigSpec.IntValue JOURNAL_FLUSH_MILLIS;

    /** DimThread présent : couper son tick multithread (voir {@code DimThreadCompat}). */
    public static ForgeConfigSpec.BooleanValue DISABLE_DIMTHREAD;

    private CoreConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("core");
        JOURNAL_FLUSH_MILLIS = b.comment("Intervalle d'écriture par lots des journaux (ms).")
                .defineInRange("journalFlushMillis", 1000, 100, 60000);
        DISABLE_DIMTHREAD = b.comment("Si DimThread est installé, met la règle dimthread_active à false : le mod n'est",
                        "pas compatible avec des dimensions sur des fils séparés (arrêt du serveur possible).")
                .define("disableDimThread", true);
        b.pop();
    }
}
