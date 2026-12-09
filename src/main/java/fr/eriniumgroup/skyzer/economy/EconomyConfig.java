package fr.eriniumgroup.skyzer.economy;

import net.minecraftforge.common.ForgeConfigSpec;
import org.apache.logging.log4j.LogManager;

/** Section {@code economy} du fichier serveur. */
public final class EconomyConfig {

    public static final String[] NAMES = {"coin_10c", "coin_50c", "coin_1", "coin_5", "coin_10", "coin_50", "bill_100", "bill_500", "bill_1000"};

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.LongValue STARTING_CENTS;
    public static ForgeConfigSpec.DoubleValue PAY_TAX_PERCENT;
    private static final ForgeConfigSpec.LongValue[] VALUES = new ForgeConfigSpec.LongValue[NAMES.length];

    private EconomyConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("economy");
        ENABLED = b.comment("Faux : l'économie est inactive.").define("enabled", true);
        STARTING_CENTS = b.comment("Solde de départ (centimes).").defineInRange("startingCents", 0L, 0L, Money.MAX_CENTS);
        PAY_TAX_PERCENT = b.comment("Taxe de /pay (pourcent), détruite.").defineInRange("payTaxPercent", 0.0, 0.0, 100.0);
        b.push("values");
        for (int i = 0; i < NAMES.length; i++) {
            VALUES[i] = b.comment("Valeur en centimes de " + NAMES[i]).defineInRange(NAMES[i], CurrencyMath.DEFAULT_VALUES[i], 1L, Money.MAX_CENTS);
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
        return valuesFrom(v);
    }

    /** Valide un jeu de valeurs : les valeurs elles-mêmes, ou les défauts (avec une erreur au journal). */
    public static long[] valuesFrom(long[] v) {
        var err = CurrencyMath.validate(v);
        if (err.isPresent()) {
            LogManager.getLogger("skyzer-economy").error("Coupures incohérentes ({}) : valeurs par défaut gardées", err.get());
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
