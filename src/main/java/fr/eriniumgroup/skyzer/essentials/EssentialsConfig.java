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

    public static ForgeConfigSpec.BooleanValue COMBAT_ENABLED;
    public static ForgeConfigSpec.IntValue COMBAT_SECONDS;
    public static ForgeConfigSpec.IntValue COMBAT_LOGOUT_SECONDS;
    public static ForgeConfigSpec.IntValue AFK_MINUTES;

    private EssentialsConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("essentials");
        ENABLED = b.comment("If false: all essentials commands are inactive.").define("enabled", true);
        b.push("teleport");
        WARMUP_SECONDS = b.comment("Seconds to stand still before a teleport.").defineInRange("warmupSeconds", 3, 0, 60);
        MOVE_TOLERANCE = b.comment("Distance (blocks) beyond which moving cancels the teleport.")
                .defineInRange("moveTolerance", 0.5, 0.0, 10.0);
        COOLDOWNS = b.comment("Cooldown per command, in seconds: \"command=seconds\".")
                .defineList("cooldowns", List.of("home=5", "spawn=5", "warp=5", "tpa=30", "tpahere=30", "back=10", "rtp=300"), o -> o instanceof String);
        b.pop();
        b.push("tpa");
        TPA_EXPIRE_SECONDS = b.comment("Lifetime of a teleport request.").defineInRange("expireSeconds", 60, 5, 3600);
        b.pop();
        b.push("rtp");
        RTP_MIN_RADIUS = b.comment("Minimum radius (at least 200: never inside the protected spawn).").defineInRange("minRadius", 500, 200, 1_000_000);
        RTP_MAX_RADIUS = b.defineInRange("maxRadius", 5000, 300, 1_000_000);
        RTP_DIMENSIONS = b.defineList("dimensions", List.of("minecraft:overworld"), o -> o instanceof String);
        RTP_ATTEMPTS = b.comment("Attempts before giving up.").defineInRange("attempts", 16, 1, 200);
        b.pop();
        b.push("combat");
        COMBAT_ENABLED = b.comment("Fights between players block teleports and escaping by logging out.").define("enabled", true);
        COMBAT_SECONDS = b.comment("Seconds a player stays in combat after a hit given or received.").defineInRange("seconds", 15, 1, 600);
        COMBAT_LOGOUT_SECONDS = b.comment("Seconds the body stays in the world when a player logs out in combat (0: leaves at once).")
                .defineInRange("logoutSeconds", 60, 0, 600);
        b.pop();
        b.push("afk");
        AFK_MINUTES = b.comment("Minutes without moving before a player is shown as away in the player list (0: never).").defineInRange("minutes", 5, 0, 600);
        b.pop();
        b.push("kits");
        STARTER_KIT = b.comment("Kit given on first login (empty: none).").define("starterKit", "depart");
        b.pop();
        b.push("sanctions");
        BAN_IP_BY_DEFAULT = b.comment("A /ban also bans the IP address.").define("banIpByDefault", false);
        b.pop();
        b.push("mute");
        MUTE_BLOCKED = b.comment("Commands a muted player cannot use.")
                .defineList("blockedCommands", List.of("msg", "tell", "w", "r", "me", "mail", "say", "trade"), o -> o instanceof String);
        b.pop();
        b.pop();
    }
}
