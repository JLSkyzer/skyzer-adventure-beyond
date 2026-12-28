package fr.eriniumgroup.skyzer.economy;

import net.minecraftforge.common.ForgeConfigSpec;
import org.apache.logging.log4j.LogManager;

import java.util.Arrays;

/** Section {@code economy} du fichier serveur. */
public final class EconomyConfig {

    public static final String[] NAMES = {"coin_10c", "coin_50c", "coin_1", "coin_5", "coin_10", "coin_50", "bill_100", "bill_500", "bill_1000"};

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.LongValue STARTING_CENTS;
    public static ForgeConfigSpec.DoubleValue PAY_TAX_PERCENT;
    private static final ForgeConfigSpec.LongValue[] VALUES = new ForgeConfigSpec.LongValue[NAMES.length];

    /** Dernières valeurs lues, et ce qu'il faut en faire : vérifier un système de coupures coûte des millisecondes. */
    private record Checked(long[] raw, long[] kept) {}

    private static volatile Checked checked;

    private EconomyConfig() {}

    public static ForgeConfigSpec.IntValue JOURNAL_DAYS, PAY_DELAY_SECONDS;
    public static ForgeConfigSpec.LongValue MIN_PAY_CENTS;

    /** Faux : ni virement, ni Borne, ni Comptoir, ni Messager, ni échange. */
    public static boolean enabled() {
        try {
            return ENABLED.get();
        } catch (RuntimeException e) {
            return true;
        }
    }

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("economy");
        ENABLED = b.comment("If false: the economy is inactive.").define("enabled", true);
        STARTING_CENTS = b.comment("Starting balance (cents).").defineInRange("startingCents", 0L, 0L, Money.MAX_CENTS);
        PAY_TAX_PERCENT = b.comment("Tax on /pay (percent), destroyed.").defineInRange("payTaxPercent", 0.0, 0.0, 100.0);
        JOURNAL_DAYS = b.comment("Days the money journal is kept on disk (0: forever). Old files are removed at startup.").defineInRange("journalDays", 365, 0, 36_500);
        MIN_PAY_CENTS = b.comment("Smallest transfer between players (cents).").defineInRange("minPayCents", 100L, 1L, Money.MAX_CENTS);
        PAY_DELAY_SECONDS = b.comment("Delay between two transfers of the same player (seconds, 0: none).").defineInRange("payDelaySeconds", 2, 0, 3600);
        b.push("values");
        for (int i = 0; i < NAMES.length; i++) {
            VALUES[i] = b.comment("Value in cents of " + NAMES[i]).defineInRange(NAMES[i], CurrencyMath.DEFAULT_VALUES[i], 1L, Money.MAX_CENTS);
        }
        b.pop();
        b.pop();
    }

    /** Valeurs des coupures : celles de la configuration si elles forment un système valide, sinon les défauts. */
    public static long[] values() {
        long[] v = new long[NAMES.length];
        try {
            for (int i = 0; i < v.length; i++) {
                v[i] = VALUES[i].get();
            }
        } catch (RuntimeException e) {
            return CurrencyMath.DEFAULT_VALUES.clone();
        }
        Checked c = checked;
        if (c == null || !Arrays.equals(c.raw(), v)) {
            c = new Checked(v, valuesFrom(v));
            checked = c;
        }
        return c.kept().clone();
    }

    /** Valide un jeu de valeurs : les valeurs elles-mêmes, ou les défauts (avec une erreur au journal). */
    public static long[] valuesFrom(long[] v) {
        var err = CurrencyMath.validate(v);
        if (err.isPresent()) {
            LogManager.getLogger("skyzer-economy").error("Inconsistent denominations ({}): default values kept", err.get());
            return CurrencyMath.DEFAULT_VALUES.clone();
        }
        return v;
    }

    public static int payTaxBasisPoints() {
        try {
            return PaymentMath.basisPoints(PAY_TAX_PERCENT.get());
        } catch (RuntimeException e) {
            return 0;
        }
    }
}
