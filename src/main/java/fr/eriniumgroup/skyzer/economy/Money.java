package fr.eriniumgroup.skyzer.economy;

import java.util.Locale;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Montants en centimes (long) : affichage fr/en et lecture. Jamais de double. */
public final class Money {

    public static final long MAX_CENTS = 99_999_999_999_999L;
    private static final Pattern PARSE = Pattern.compile("^(\\d{1,12})(?:[.,](\\d{1,2}))?$");
    private static final String NB = "\u00a0";

    private Money() {}

    public static String format(long cents, Locale locale) {
        boolean fr = "fr".equals(locale.getLanguage());
        boolean neg = cents < 0;
        long abs = Math.abs(cents);
        String whole = Long.toString(abs / 100);
        String group = fr ? NB : ",";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < whole.length(); i++) {
            if (i > 0 && (whole.length() - i) % 3 == 0) {
                sb.append(group);
            }
            sb.append(whole.charAt(i));
        }
        sb.append(fr ? ',' : '.').append(String.format(Locale.ROOT, "%02d", abs % 100)).append(NB).append('⟡');
        return (neg ? "-" : "") + sb;
    }

    public static OptionalLong parse(String text) {
        if (text == null) {
            return OptionalLong.empty();
        }
        String s = text.replace(" ", "").replace(NB, "").replace("\u202f", "");
        Matcher m = PARSE.matcher(s);
        if (!m.matches()) {
            return OptionalLong.empty();
        }
        long whole = Long.parseLong(m.group(1));
        String d = m.group(2) == null ? "00" : (m.group(2).length() == 1 ? m.group(2) + "0" : m.group(2));
        long cents = whole * 100 + Long.parseLong(d);
        return cents > MAX_CENTS ? OptionalLong.empty() : OptionalLong.of(cents);
    }

    /** Langue du joueur ({@code fr_fr} → français, le reste → anglais). */
    public static Locale locale(net.minecraft.server.level.ServerPlayer p) {
        String l = p.getLanguage();
        return l != null && l.toLowerCase(Locale.ROOT).startsWith("fr") ? Locale.FRENCH : Locale.ENGLISH;
    }
}
