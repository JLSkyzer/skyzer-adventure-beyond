package fr.eriniumgroup.skyzer.core.text;

import net.minecraft.network.chat.MutableComponent;

import java.util.Locale;
import java.util.OptionalLong;

/** Durées saisies par les joueurs : {@code 1w2d12h}, unités s m h d w (comme /rank give d'Erinium), et les formes courantes : {@code 10min}, {@code 2j}. */
public final class Durations {

    private Durations() {}

    public static OptionalLong parse(String text) {
        if (text == null || text.isEmpty()) {
            return OptionalLong.empty();
        }
        String s = text.toLowerCase(Locale.ROOT);
        long total = 0;
        int i = 0;
        try {
            while (i < s.length()) {
                int start = i;
                while (i < s.length() && Character.isDigit(s.charAt(i))) {
                    i++;
                }
                if (start == i || i == s.length() || i - start > 12) {
                    return OptionalLong.empty();
                }
                long n = Long.parseLong(s.substring(start, i));
                int word = i;
                while (i < s.length() && Character.isLetter(s.charAt(i))) {
                    i++;
                }
                long unit = switch (s.substring(word, i)) {
                    case "s", "sec" -> 1_000L;
                    case "m", "mn", "min" -> 60_000L;
                    case "h" -> 3_600_000L;
                    case "d", "j" -> 86_400_000L;
                    case "w", "sem" -> 604_800_000L;
                    default -> -1L;
                };
                if (unit < 0) {
                    return OptionalLong.empty();
                }
                total = Math.addExact(total, Math.multiplyExact(n, unit));
            }
        } catch (ArithmeticException | NumberFormatException e) {
            return OptionalLong.empty();
        }
        return total > 0 ? OptionalLong.of(total) : OptionalLong.empty();
    }

    public static MutableComponent format(long millis) {
        return Formats.duration(millis);
    }
}
