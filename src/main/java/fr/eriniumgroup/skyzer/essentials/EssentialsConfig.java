package fr.eriniumgroup.skyzer.essentials;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/** Section {@code essentials} du fichier serveur (§15). */
public final class EssentialsConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.IntValue WARMUP_SECONDS;
    public static ForgeConfigSpec.DoubleValue MOVE_TOLERANCE;
    public static ForgeConfigSpec.ConfigValue<List<? extends String>> COOLDOWNS;
    public static ForgeConfigSpec.IntValue TPA_EXPIRE_SECONDS;
    public static ForgeConfigSpec.IntValue RTP_MIN_RADIUS;
    public static ForgeConfigSpec.IntValue RTP_MAX_RADIUS;
    public static ForgeConfigSpec.ConfigValue<List<? extends String>> RTP_DIMENSIONS;
    public static ForgeConfigSpec.IntValue RTP_ATTEMPTS;
    public static ForgeConfigSpec.ConfigValue<String> STARTER_KIT;
    public static ForgeConfigSpec.BooleanValue BAN_IP_BY_DEFAULT;
    public static ForgeConfigSpec.ConfigValue<List<? extends String>> MUTE_BLOCKED;

    private EssentialsConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("essentials");
        ENABLED = b.comment("Faux : toutes les commandes essentials sont inactives.").define("enabled", true);
        b.push("teleport");
        WARMUP_SECONDS = b.comment("Secondes d'immobilité avant une téléportation.").defineInRange("warmupSeconds", 3, 0, 60);
        MOVE_TOLERANCE = b.comment("Distance (blocs) au-delà de laquelle un mouvement annule la téléportation.")
                .defineInRange("moveTolerance", 0.5, 0.0, 10.0);
        COOLDOWNS = b.comment("Délai de réutilisation par commande, en secondes : \"commande=secondes\".")
                .defineList("cooldowns", List.of("home=5", "spawn=5", "warp=5", "tpa=30", "tpahere=30", "back=10", "rtp=300"), o -> o instanceof String);
        b.pop();
        b.push("tpa");
        TPA_EXPIRE_SECONDS = b.comment("Durée de vie d'une demande de téléportation.").defineInRange("expireSeconds", 60, 5, 3600);
        b.pop();
        b.push("rtp");
        RTP_MIN_RADIUS = b.comment("Rayon minimal (200 au moins : jamais dans le spawn protégé).").defineInRange("minRadius", 500, 200, 1_000_000);
        RTP_MAX_RADIUS = b.defineInRange("maxRadius", 5000, 300, 1_000_000);
        RTP_DIMENSIONS = b.defineList("dimensions", List.of("minecraft:overworld"), o -> o instanceof String);
        RTP_ATTEMPTS = b.comment("Tirages avant d'abandonner.").defineInRange("attempts", 16, 1, 200);
        b.pop();
        b.push("kits");
        STARTER_KIT = b.comment("Kit donné à la première connexion (vide : aucun).").define("starterKit", "depart");
        b.pop();
        b.push("sanctions");
        BAN_IP_BY_DEFAULT = b.comment("Un /ban bannit aussi l'adresse IP.").define("banIpByDefault", false);
        b.pop();
        b.push("mute");
        MUTE_BLOCKED = b.comment("Commandes interdites à un joueur muet.")
                .defineList("blockedCommands", List.of("msg", "tell", "w", "r", "me", "mail", "say", "trade"), o -> o instanceof String);
        b.pop();
        b.pop();
    }
}
