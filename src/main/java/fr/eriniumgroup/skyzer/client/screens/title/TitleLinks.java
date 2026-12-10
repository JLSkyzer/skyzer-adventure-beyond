package fr.eriniumgroup.skyzer.client.screens.title;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Liens de l'accueil, lus dans la configuration locale : {@code "<clé ou texte>|<adresse http(s)>"}. Pur. */
public final class TitleLinks {

    public static final int MAX = 6;

    public record Link(String labelKey, String url) {}

    private TitleLinks() {}

    public static List<Link> parse(List<? extends String> lines) {
        List<Link> out = new ArrayList<>();
        for (String line : lines) {
            if (line == null || out.size() >= MAX) {
                continue;
            }
            int bar = line.indexOf('|');
            if (bar <= 0) {
                continue;
            }
            String label = line.substring(0, bar).trim();
            String url = line.substring(bar + 1).trim();
            if (!label.isEmpty() && safe(url)) {
                out.add(new Link(label, url));
            }
        }
        return out;
    }

    private static boolean safe(String url) {
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            return (scheme.equals("https") || scheme.equals("http")) && uri.getHost() != null;
        } catch (URISyntaxException e) {
            return false;
        }
    }
}
