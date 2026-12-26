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

    private CrewConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("crew");
        ENABLED = b.comment("Équipages. Faux : FTB Teams s'il est présent, sinon chacun pour soi. Rien n'est effacé.")
                .define("enabled", true);
        FOUND_CENTS = b.comment("Prix pour fonder un Équipage (centimes, détruits).").defineInRange("foundCents", 50_000L, 0L, Money.MAX_CENTS);
        MAX_MEMBERS = b.comment("Taille maximale. Relevable par la permission skyzer_beyond.crew.max_members d'un membre.")
                .defineInRange("maxMembers", 8, 1, 100);
        INVITE_DAYS = b.comment("Durée de vie d'une invitation ou d'une candidature.").defineInRange("inviteDays", 7, 1, 90);
        CAPTAIN_ABSENT_DAYS = b.comment("Jours sans connexion du Capitaine avant qu'un Second puisse reprendre le commandement.")
                .defineInRange("captainAbsentDays", 30, 1, 3650);
        RENAME_DAYS = b.comment("Jours entre deux changements de nom ou de sigle.").defineInRange("renameDays", 7, 0, 365);
        DEFAULT_CAP = b.comment("Plafond de retrait par jour d'un rang, tant que le Capitaine ne l'a pas changé (centimes, -1 : sans limite).")
                .defineInRange("defaultWithdrawCents", 100_000L, -1L, Money.MAX_CENTS);
        MAX_ALLIES = b.comment("Nombre d'alliances au plus.").defineInRange("maxAllies", 5, 0, 50);
        FORBIDDEN = b.comment("Mots interdits dans les noms et sigles (sans tenir compte de la casse ni des accents).")
                .defineList("forbiddenWords", List.of("admin", "staff", "modo", "moderateur", "skyzer", "console"), o -> o instanceof String);
        b.push("contract");
        CONTRACT_ENABLED = b.comment("Contrat d'Équipage de la semaine.").define("enabled", true);
        CONTRACT_ACTIVE_DAYS = b.comment("Un membre compte comme actif s'il s'est connecté depuis ce nombre de jours.")
                .defineInRange("activeDays", 7, 1, 60);
        CONTRACT_MIN_SHARE = b.comment("Part de l'objectif à faire soi-même pour toucher la réputation (0.05 = 5 %).")
                .defineInRange("minShare", 0.05, 0.0, 1.0);
        CONTRACT_PER_MEMBER = b.comment("Quantité et prime ajoutées par membre actif au-delà du premier (0.75 = +75 %).")
                .defineInRange("perMember", 0.75, 0.0, 2.0);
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

    public static double contractPerMember() {
        return read(CONTRACT_PER_MEMBER, 0.75);
    }

    private static long days(int n) {
        return n * 86_400_000L;
    }
}
