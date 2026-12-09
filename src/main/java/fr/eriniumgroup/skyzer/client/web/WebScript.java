package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.Gson;
import com.google.gson.JsonElement;

import java.util.regex.Pattern;

/**
 * Construit les appels JavaScript jeu → page. Jamais de concaténation de texte joueur : les arguments passent par
 * Gson (guillemets, chevrons et séparateurs de ligne échappés), le nom de fonction est validé.
 */
public final class WebScript {

    private static final Pattern FUNCTION = Pattern.compile("[A-Za-z_$][A-Za-z0-9_$.]*");
    private static final Gson GSON = new Gson();

    private WebScript() {}

    public static String call(String function, JsonElement... args) {
        if (function == null || !FUNCTION.matcher(function).matches()) {
            throw new IllegalArgumentException("nom de fonction invalide : " + function);
        }
        StringBuilder sb = new StringBuilder(function).append('(');
        for (int i = 0; i < args.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(GSON.toJson(args[i]));
        }
        return sb.append(')').toString().replace(String.valueOf((char) 0x2028), "\\u2028").replace(String.valueOf((char) 0x2029), "\\u2029");
    }
}
