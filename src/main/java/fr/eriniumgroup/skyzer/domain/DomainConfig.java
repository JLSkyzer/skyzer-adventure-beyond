package fr.eriniumgroup.skyzer.domain;

import fr.eriniumgroup.skyzer.economy.Money;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;
import java.util.function.Supplier;

/** Section {@code domain} du fichier serveur. Les accesseurs rendent le défaut tant que le fichier n'est pas chargé. */
public final class DomainConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.LongValue BASE_CENTS;
    public static ForgeConfigSpec.DoubleValue STEP;
    public static ForgeConfigSpec.DoubleValue REFUND;
    public static ForgeConfigSpec.IntValue PLAYER_CHUNKS;
    public static ForgeConfigSpec.IntValue CREW_CHUNKS;
    public static ForgeConfigSpec.IntValue PLAYER_DOMAINS;
    public static ForgeConfigSpec.IntValue CREW_DOMAINS;
    public static ForgeConfigSpec.IntValue DISTANCE;
    public static ForgeConfigSpec.ConfigValue<List<? extends String>> FORBIDDEN_DIMS;
    public static ForgeConfigSpec.IntValue ORPHAN_DAYS;
    public static ForgeConfigSpec.IntValue BACKUP_DAYS;
    public static ForgeConfigSpec.BooleanValue UPKEEP;
    public static ForgeConfigSpec.LongValue UPKEEP_CENTS;
    public static ForgeConfigSpec.IntValue INACTIVE_DAYS;
    public static ForgeConfigSpec.DoubleValue UPGRADE_FACTOR;
    public static ForgeConfigSpec.IntValue ANCHOR_MINUTES;
    public static ForgeConfigSpec.IntValue ANCHOR_TOTAL;
    public static ForgeConfigSpec.IntValue MAX_PLOTS;

    private DomainConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("domain");
        ENABLED = b.comment("Domains. If false: they can no longer be created or expanded, but existing ones stay protected.")
                .define("enabled", true);
        BASE_CENTS = b.comment("Price of the first chunk bought beyond the core (cents, destroyed).").defineInRange("chunkBaseCents", 10_000L, 0L, Money.MAX_CENTS);
        STEP = b.comment("Increase per chunk already bought: price(n) = base × (1 + step × n).").defineInRange("chunkStep", 0.05, 0.0, 10.0);
        REFUND = b.comment("Share of the price refunded when a chunk is released.").defineInRange("refundShare", 0.5, 0.0, 1.0);
        PLAYER_CHUNKS = b.comment("Maximum chunks for a player, cores included. skyzer_beyond.domain.max_chunks can raise it.")
                .defineInRange("playerChunks", 64, 9, 10_000);
        CREW_CHUNKS = b.comment("Maximum chunks for a Crew, cores included.").defineInRange("crewChunks", 256, 9, 10_000);
        PLAYER_DOMAINS = b.comment("Maximum Domains for a player, outposts included. skyzer_beyond.domain.max_domains can raise it.")
                .defineInRange("playerDomains", 1, 0, 100);
        CREW_DOMAINS = b.comment("Maximum Domains for a Crew: one main Domain, the others are outposts.").defineInRange("crewDomains", 3, 0, 100);
        DISTANCE = b.comment("Free chunks to leave between two Domains that are not allied.").defineInRange("distance", 2, 0, 32);
        FORBIDDEN_DIMS = b.comment("Dimensions where no Domain can be created.")
                .defineList("forbiddenDimensions", List.of(), o -> o instanceof String s && ResourceLocation.isValidResourceLocation(s));
        ORPHAN_DAYS = b.comment("Days granted to the extra Domains a disbanded Crew leaves to its Captain.").defineInRange("orphanDays", 7, 1, 365);
        BACKUP_DAYS = b.comment("Days during which a Domain released by the staff can be restored.").defineInRange("backupDays", 30, 1, 365);
        UPKEEP = b.comment("Weekly upkeep of bought chunks. Always off in singleplayer. Time only counts while the server is running.")
                .define("upkeep", true);
        UPKEEP_CENTS = b.comment("Upkeep of one bought chunk, per week (cents, destroyed). The core is free.")
                .defineInRange("upkeepCents", 500L, 0L, Money.MAX_CENTS);
        INACTIVE_DAYS = b.comment("Days without any member logging in before a Domain is released, core included. 0: never.")
                .defineInRange("inactiveDays", 0, 0, 3650);
        UPGRADE_FACTOR = b.comment("Multiplies the Shard price of the Beacon upgrades.").defineInRange("upgradeFactor", 1.0, 0.0, 100.0);
        ANCHOR_MINUTES = b.comment("Anchor: minutes during which chunks stay loaded after the last member leaves.")
                .defineInRange("anchorMinutes", 30, 0, 10_080);
        ANCHOR_TOTAL = b.comment("Anchor: maximum chunks kept loaded across the whole server.").defineInRange("anchorTotal", 512, 0, 10_000);
        MAX_PLOTS = b.comment("Maximum Plots per Domain.").defineInRange("maxPlots", 64, 0, 512);
        b.pop();
    }

    private static <T> T read(Supplier<T> value, T def) {
        try {
            return value == null ? def : value.get();
        } catch (IllegalStateException e) {
            return def;
        }
    }

    public static boolean enabled() {
        return read(ENABLED, true);
    }

    public static long baseCents() {
        return read(BASE_CENTS, 10_000L);
    }

    public static double step() {
        return read(STEP, 0.05);
    }

    public static double refundShare() {
        return read(REFUND, 0.5);
    }

    public static int maxChunks(boolean crew) {
        return crew ? read(CREW_CHUNKS, 256) : read(PLAYER_CHUNKS, 64);
    }

    public static int maxDomains(boolean crew) {
        return crew ? read(CREW_DOMAINS, 3) : read(PLAYER_DOMAINS, 1);
    }

    public static int distance() {
        return read(DISTANCE, 2);
    }

    public static boolean dimensionForbidden(ResourceLocation dim) {
        return DomainConfig.<List<? extends String>>read(FORBIDDEN_DIMS == null ? null : FORBIDDEN_DIMS::get, List.of()).contains(dim.toString());
    }

    public static long orphanMillis() {
        return read(ORPHAN_DAYS, 7) * 86_400_000L;
    }

    public static long backupMillis() {
        return read(BACKUP_DAYS, 30) * 86_400_000L;
    }

    public static boolean upkeep() {
        return read(UPKEEP, true);
    }

    public static long upkeepCents() {
        return read(UPKEEP_CENTS, 500L);
    }

    public static int inactiveDays() {
        return read(INACTIVE_DAYS, 0);
    }

    public static double upgradeFactor() {
        return read(UPGRADE_FACTOR, 1.0);
    }

    public static long anchorGraceMillis() {
        return read(ANCHOR_MINUTES, 30) * 60_000L;
    }

    public static int anchorTotal() {
        return read(ANCHOR_TOTAL, 512);
    }

    public static int maxPlots() {
        return read(MAX_PLOTS, 64);
    }
}
