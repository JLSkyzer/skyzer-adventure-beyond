package fr.eriniumgroup.skyzer.economy;

/** Taxe de /pay : arrondie à l'inférieur au centime. */
public final class PaymentMath {

    private PaymentMath() {}

    public static long tax(long cents, int basisPoints) {
        return java.math.BigInteger.valueOf(cents).multiply(java.math.BigInteger.valueOf(basisPoints))
                .divide(java.math.BigInteger.valueOf(10_000)).longValue();
    }

    public static int basisPoints(double percent) {
        return (int) Math.max(0, Math.min(10_000, Math.round(percent * 100)));
    }
}
