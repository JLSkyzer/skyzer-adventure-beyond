package fr.eriniumgroup.skyzer.crew;

import fr.eriniumgroup.skyzer.economy.Money;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;
import java.util.function.Supplier;

/** Section {@code crew} du fichier serveur. Les accesseurs rendent le défaut tant que le fichier n'est pas chargé. */
public final class CrewConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.LongValue FOUND_CENTS;
    public static ForgeConfigSpec.IntValue MAX_MEMBERS;
    public static ForgeConfigSpec.IntValue INVITE_DAYS;
    public static ForgeConfigSpec.IntValue CAPTAIN_ABSENT_DAYS;
    public static ForgeConfigSpec.IntValue RENAME_DAYS;
    public static ForgeConfigSpec.LongValue DEFAULT_CAP;
    public static ForgeConfigSpec.IntValue MAX_ALLIES;
    public static ForgeConfigSpec.ConfigValue<List<? extends String>> FORBIDDEN;
    public static ForgeConfigSpec.BooleanValue CONTRACT_ENABLED;
    public static ForgeConfigSpec.IntValue CONTRACT_ACTIVE_DAYS;
    public static ForgeConfigSpec.DoubleValue CONTRACT_MIN_SHARE;
    public static ForgeConfigSpec.DoubleValue CONTRACT_PER_MEMBER;
    public static ForgeConfigSpec.LongValue CONTRACT_CHANGE;

    private CrewConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("crew");
        ENABLED = b.comment("Crews. If false: FTB Teams when present, otherwise everyone plays alone. Nothing is erased.")
                .define("enabled", true);
        FOUND_CENTS = b.comment("Price to found a Crew (cents, destroyed).").defineInRange("foundCents", 50_000L, 0L, Money.MAX_CENTS);
        MAX_MEMBERS = b.comment("Maximum size. A member's skyzer_beyond.crew.max_members permission can raise it.")
                .defineInRange("maxMembers", 8, 1, 100);
        INVITE_DAYS = b.comment("Lifetime of an invitation or an application.").defineInRange("inviteDays", 7, 1, 90);
        CAPTAIN_ABSENT_DAYS = b.comment("Days without a login from the Captain before a Second can take command.")
                .defineInRange("captainAbsentDays", 30, 1, 3650);
        RENAME_DAYS = b.comment("Days between two changes of name or tag.").defineInRange("renameDays", 7, 0, 365);
        DEFAULT_CAP = b.comment("Daily withdrawal cap of a rank until the Captain changes it (cents, -1: no limit).")
                .defineInRange("defaultWithdrawCents", 100_000L, -1L, Money.MAX_CENTS);
        MAX_ALLIES = b.comment("Maximum number of alliances.").defineInRange("maxAllies", 5, 0, 50);
        FORBIDDEN = b.comment("Words forbidden in names and tags (case and accents are ignored).")
                .defineList("forbiddenWords", List.of("admin", "staff", "modo", "moderateur", "skyzer", "console"), o -> o instanceof String);
        b.push("contract");
        CONTRACT_ENABLED = b.comment("Weekly Crew contract.").define("enabled", true);
        CONTRACT_ACTIVE_DAYS = b.comment("A member counts as active if they logged in within this number of days.")
                .defineInRange("activeDays", 7, 1, 60);
        CONTRACT_MIN_SHARE = b.comment("Share of the objective a member must do to earn the reputation (0.05 = 5%).")
                .defineInRange("minShare", 0.05, 0.0, 1.0);
        CONTRACT_PER_MEMBER = b.comment("Quantity and bonus added per active member beyond the first (0.75 = +75%).")
                .defineInRange("perMember", 0.75, 0.0, 2.0);
        CONTRACT_CHANGE = b.comment("Price of the one change of contract allowed per week, taken from the Crew vault (cents, -1: no change).")
                .defineInRange("changeCents", 10_000L, -1L, Money.MAX_CENTS);
        b.pop();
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

    public static long foundCents() {
        return read(FOUND_CENTS, 50_000L);
    }

    public static int maxMembers() {
        return read(MAX_MEMBERS, 8);
    }

    public static long inviteMillis() {
        return days(read(INVITE_DAYS, 7));
    }

    public static long captainAbsentMillis() {
        return days(read(CAPTAIN_ABSENT_DAYS, 30));
    }

    public static long renameMillis() {
        return days(read(RENAME_DAYS, 7));
    }

    public static long defaultCap() {
        return read(DEFAULT_CAP, 100_000L);
    }

    public static int maxAllies() {
        return read(MAX_ALLIES, 5);
    }

    public static List<? extends String> forbidden() {
        return read(FORBIDDEN, List.of());
    }

    public static boolean contractEnabled() {
        return enabled() && read(CONTRACT_ENABLED, true);
    }

    public static long contractActiveMillis() {
        return days(read(CONTRACT_ACTIVE_DAYS, 7));
    }

    public static double contractMinShare() {
        return read(CONTRACT_MIN_SHARE, 0.05);
    }

    /** Prix du changement de Contrat ; négatif : interdit. */
    public static long contractChangeCents() {
        return read(CONTRACT_CHANGE, 10_000L);
    }

    public static double contractPerMember() {
        return read(CONTRACT_PER_MEMBER, 0.75);
    }

    private static long days(int n) {
        return n * 86_400_000L;
    }
}
