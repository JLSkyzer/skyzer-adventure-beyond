package fr.eriniumgroup.skyzer.vigie.logic;

/** Quantités abrégées de l'écran de face : {@code 999}, {@code 1.5k}, {@code 1M}. Tronque, ne surestime jamais. */
public final class QuantityFormat {

    private static final String SUFFIXES = "kMGTPE";

    private QuantityFormat() {}

    public static String compact(long q) {
        if (q < 1000) {
            return Long.toString(q);
        }
        long unit = 1000;
        int i = 0;
        while (q / unit >= 1000 && i < SUFFIXES.length() - 1) {
            unit *= 1000;
            i++;
        }
        long whole = q / unit;
        long tenth = q % unit / (unit / 10);
        return (tenth == 0 ? Long.toString(whole) : whole + "." + tenth) + SUFFIXES.charAt(i);
    }
}
