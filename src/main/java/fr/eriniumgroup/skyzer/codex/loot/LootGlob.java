package fr.eriniumgroup.skyzer.codex.loot;

import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/** Motif de table {@code ns:chemin} : {@code *} = tout sauf « / », {@code **} = tout ; le namespace {@code *} est admis. */
public final class LootGlob {

    private static final int MAX_CACHE = 512;
    private static final Map<String, Pattern> CACHE = new ConcurrentHashMap<>();

    private LootGlob() {}

    public static boolean matches(String pattern, ResourceLocation id) {
        Pattern p = CACHE.get(pattern);
        if (p == null) {
            p = compile(pattern);
            if (CACHE.size() < MAX_CACHE) {
                CACHE.put(pattern, p);
            }
        }
        return p.matcher(id.toString()).matches();
    }

    private static Pattern compile(String pattern) {
        StringBuilder regex = new StringBuilder();
        int colon = pattern.indexOf(':');
        int from = 0;
        if (colon >= 0 && pattern.substring(0, colon).equals("*")) {
            regex.append("[^:]*:");
            from = colon + 1;
        }
        for (int i = from; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            if (c == '*') {
                if (i + 1 < pattern.length() && pattern.charAt(i + 1) == '*') {
                    regex.append(".*");
                    i++;
                } else {
                    regex.append("[^/:]*");
                }
            } else {
                regex.append(Pattern.quote(String.valueOf(c)));
            }
        }
        return Pattern.compile(regex.toString());
    }
}
