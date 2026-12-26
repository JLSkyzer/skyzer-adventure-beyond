package fr.eriniumgroup.skyzer.client.web;

import fr.eriniumgroup.skyzer.crew.Crest;
import fr.eriniumgroup.skyzer.web.WebProtocol;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Adresses des pages locales {@code mod://skyzer_beyond/…} : seules ces adresses sont servies (§14 bis), aucune URL
 * externe, aucune sortie du dossier des pages. Logique pure.
 */
public final class WebPages {

    public static final String BASE = "mod://skyzer_beyond/";
    public static final String RESOURCE_ROOT = "/assets/skyzer_beyond/html/";
    public static final String BLANK = "about:blank";

    private static final Pattern PATH_CHARS = Pattern.compile("[a-z0-9_./-]+");
    private static final Pattern ICON = Pattern.compile("icon/([a-z0-9_.-]+)/([a-z0-9_./-]+)");
    private static final Pattern NBT_QUERY = Pattern.compile("nbt=([0-9a-f]{16})");
    private static final Pattern AVATAR = Pattern.compile("avatar/([0-9a-f]{32})\\.png");

    private static final Pattern TERRAIN = Pattern.compile("terrain/(-?\\d{1,8})_(-?\\d{1,8})_(\\d{1,2})\\.png");
    private static final Pattern TERRAIN_QUERY = Pattern.compile("v=\\d{1,16}");

    private static final Pattern CREST =
            Pattern.compile("crest/([a-z0-9_]{1,32})\\.([a-z0-9_]{1,32})\\.([0-9a-f]{6})\\.([0-9a-f]{6})\\.(64|128|256)\\.png");

    private WebPages() {}

    /** Ce que l'adresse désigne. */
    public sealed interface Route permits Page, Icon, Avatar, Terrain, CrestImage {}

    public record Page(String resourcePath) implements Route {}

    public record Icon(String namespace, String path, @Nullable String nbtHash) implements Route {}

    public record Avatar(UUID uuid) implements Route {}

    /** Carré de {@code size} × {@code size} chunks vu de dessus, à partir du chunk ({@code x}, {@code z}). */
    public record Terrain(int x, int z, int size) implements Route {}

    /** Blason peint, {@code size} pixels de côté. */
    public record CrestImage(Crest crest, int size) implements Route {}

    public static String page(String screen) {
        if (!WebProtocol.validScreen(screen)) {
            throw new IllegalArgumentException("invalid screen name: " + screen);
        }
        return BASE + screen + "/index.html";
    }

    public static String avatarUrl(UUID uuid) {
        return BASE + "avatar/" + uuid.toString().replace("-", "") + ".png";
    }

    public static boolean isAllowed(String url) {
        return BLANK.equals(url) || route(url).isPresent();
    }

    public static Optional<Route> route(String url) {
        if (url == null || !url.startsWith(BASE)) {
            return Optional.empty();
        }
        String rest = url.substring(BASE.length());
        String query = null;
        int q = rest.indexOf('?');
        if (q >= 0) {
            query = rest.substring(q + 1);
            rest = rest.substring(0, q);
        }
        if (rest.isEmpty() || !PATH_CHARS.matcher(rest).matches() || rest.startsWith("/") || rest.contains("//")
                || rest.contains("..") || rest.endsWith("/")) {
            return Optional.empty();
        }
        if (rest.startsWith("avatar/")) {
            Matcher m = AVATAR.matcher(rest);
            if (query != null || !m.matches()) {
                return Optional.empty();
            }
            String h = m.group(1);
            long hi = Long.parseUnsignedLong(h.substring(0, 16), 16);
            long lo = Long.parseUnsignedLong(h.substring(16), 16);
            return Optional.of(new Avatar(new UUID(hi, lo)));
        }
        if (rest.startsWith("crest/")) {
            Matcher m = CREST.matcher(rest);
            if (query != null || !m.matches()) {
                return Optional.empty();
            }
            return Optional.of(new CrestImage(new Crest(m.group(1), m.group(2), Integer.parseInt(m.group(3), 16),
                    Integer.parseInt(m.group(4), 16)), Integer.parseInt(m.group(5))));
        }
        if (rest.startsWith("terrain/")) {
            Matcher m = TERRAIN.matcher(rest);
            if (!m.matches() || query != null && !TERRAIN_QUERY.matcher(query).matches()) {
                return Optional.empty();
            }
            return Optional.of(new Terrain(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))));
        }
        if (rest.startsWith("icon/")) {
            Matcher m = ICON.matcher(rest);
            if (!m.matches()) {
                return Optional.empty();
            }
            String hash = null;
            if (query != null) {
                Matcher n = NBT_QUERY.matcher(query);
                if (!n.matches()) {
                    return Optional.empty();
                }
                hash = n.group(1);
            }
            return Optional.of(new Icon(m.group(1), m.group(2), hash));
        }
        if (query != null) {
            return Optional.empty();
        }
        return Optional.of(new Page(RESOURCE_ROOT + rest));
    }
}
