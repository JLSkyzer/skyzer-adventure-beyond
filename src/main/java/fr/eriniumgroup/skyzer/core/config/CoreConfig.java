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
        JOURNAL_FLUSH_MILLIS = b.comment("Interval between two batched journal writes (ms).")
                .defineInRange("journalFlushMillis", 1000, 100, 60000);
        DISABLE_DIMTHREAD = b.comment("If DimThread is installed, sets the dimthread_active rule to false: the mod is",
                        "not compatible with dimensions running on separate threads (the server may stop).")
                .define("disableDimThread", true);
        b.pop();
    }
}
