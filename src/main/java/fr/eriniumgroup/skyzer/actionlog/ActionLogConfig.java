package fr.eriniumgroup.skyzer.actionlog;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/** Section {@code actionlog} du fichier serveur (§6.3, §15). */
public final class ActionLogConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.IntValue RETENTION_DAYS;
    public static ForgeConfigSpec.IntValue FLUSH_INTERVAL_SECONDS;
    public static ForgeConfigSpec.IntValue MAX_BATCH;
    public static ForgeConfigSpec.IntValue LOOKUP_MAX_RADIUS;
    public static ForgeConfigSpec.ConfigValue<String> LOOKUP_DEFAULT_TIME;
    public static ForgeConfigSpec.IntValue MAX_RESULTS;
    public static ForgeConfigSpec.IntValue PAGE_SIZE;
    public static ForgeConfigSpec.ConfigValue<List<? extends String>> STAFF_COMMANDS;
    public static ForgeConfigSpec.BooleanValue LOG_ALL_COMMANDS_OF_STAFF;

    private static final List<String> DEFAULT_STAFF_COMMANDS = List.of(("gamemode give tp teleport kill effect enchant xp "
            + "experience op deop ban ban-ip pardon pardon-ip kick whitelist clear fill setblock summon time weather gamerule "
            + "rank eco skz sceau mute unmute tempban unban warn freeze invsee ecsee vanish god fly heal feed setspawn setwarp "
            + "delwarp broadcast sudo").split(" "));

    private ActionLogConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("actionlog");
        ENABLED = b.comment("Journal des actions (blocs, conteneurs, explosions, morts, commandes staff). Pris en compte au démarrage.")
                .define("enabled", true);
        RETENTION_DAYS = b.comment("Jours conservés ; les fichiers plus anciens sont purgés au démarrage et une fois par jour.")
                .defineInRange("retentionDays", 30, 1, 3650);
        FLUSH_INTERVAL_SECONDS = b.comment("Secondes entre deux écritures (sur un fil à part).")
                .defineInRange("flushIntervalSeconds", 2, 1, 60);
        MAX_BATCH = b.comment("Nombre d'actions qui déclenche une écriture anticipée.").defineInRange("maxBatch", 2048, 16, 65536);
        LOOKUP_MAX_RADIUS = b.comment("Rayon maximal de /skz lookup r:.").defineInRange("lookupMaxRadius", 100, 1, 1000);
        LOOKUP_DEFAULT_TIME = b.comment("Période de /skz lookup sans t: (ex. 12h, 3d).").define("lookupDefaultTime", "3d");
        MAX_RESULTS = b.comment("Résultats les plus récents rendus par une recherche.").defineInRange("maxResults", 1000, 10, 10_000);
        PAGE_SIZE = b.defineInRange("pageSize", 10, 3, 50);
        STAFF_COMMANDS = b.comment("Commandes journalisées quel que soit leur auteur (sans le /).")
                .defineList("staffCommands", DEFAULT_STAFF_COMMANDS, o -> o instanceof String);
        LOG_ALL_COMMANDS_OF_STAFF = b.comment("Journaliser toutes les commandes tapées par un membre du staff.")
                .define("logAllCommandsOfStaff", true);
        b.pop();
    }
}
