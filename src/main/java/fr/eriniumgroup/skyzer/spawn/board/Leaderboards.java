package fr.eriniumgroup.skyzer.spawn.board;

import fr.eriniumgroup.api.RankAPI;
import net.minecraft.server.MinecraftServer;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/** Registre des classements (contrat §3.16) : chaque système enregistre le sien, le Panthéon et les écrans les lisent. */
public final class Leaderboards {

    public enum ValueFormat { NUMBER, MONEY, DATE }

    /** Nœud de permission des joueurs masqués de tous les classements. */
    public static final String HIDDEN_NODE = "skyzer_beyond.leaderboard.hidden";

    private record Board(LeaderboardProvider provider, ValueFormat format) {}

    private static final Map<String, Board> BOARDS = new LinkedHashMap<>();

    private Leaderboards() {}

    public static synchronized void register(String id, LeaderboardProvider p) {
        register(id, p, ValueFormat.NUMBER);
    }

    public static synchronized void register(String id, LeaderboardProvider p, ValueFormat f) {
        BOARDS.put(id, new Board(p, f));
    }

    public static synchronized void unregister(String id) {
        BOARDS.remove(id);
    }

    /** Identifiants dans l'ordre d'enregistrement. */
    public static synchronized List<String> ids() {
        return List.copyOf(BOARDS.keySet());
    }

    public static synchronized ValueFormat format(String id) {
        Board b = BOARDS.get(id);
        return b == null ? ValueFormat.NUMBER : b.format();
    }

    public static String displayKey(String id) {
        return "skyzer_beyond.leaderboard." + id;
    }

    /** Joueur masqué : permission lue en ligne ou hors ligne par Erinium Rank. */
    public static boolean hidden(UUID player) {
        return RankAPI.hasPermission(player, HIDDEN_NODE, false);
    }

    public static List<LeaderboardEntry> topVisible(MinecraftServer server, String id, int n) {
        return topVisible(server, id, n, Leaderboards::hidden);
    }

    /** Les {@code n} premiers sans les joueurs masqués (le fournisseur est interrogé avec une marge pour compenser les retraits). */
    public static List<LeaderboardEntry> topVisible(MinecraftServer server, String id, int n, Predicate<UUID> hidden) {
        Board b;
        synchronized (Leaderboards.class) {
            b = BOARDS.get(id);
        }
        if (b == null || n <= 0) {
            return List.of();
        }
        List<LeaderboardEntry> out = new ArrayList<>();
        int ask = n;
        while (true) {
            List<LeaderboardEntry> raw = b.provider().top(server, ask);
            out.clear();
            for (LeaderboardEntry e : raw) {
                if (!hidden.test(e.player())) {
                    out.add(e);
                    if (out.size() == n) {
                        return List.copyOf(out);
                    }
                }
            }
            if (raw.size() < ask || ask >= n * 8) {
                return List.copyOf(out);
            }
            ask *= 2;
        }
    }

    /** Valeur mise en forme côté serveur : entier groupé, monnaie ou date (fuseau donné). */
    public static String valueText(ValueFormat f, long value, ZoneId zone) {
        return switch (f) {
            case NUMBER -> String.format(java.util.Locale.FRANCE, "%,d", value).replace('\u202f', ' ').replace('\u00a0', ' ');
            case MONEY -> fr.eriniumgroup.skyzer.economy.Money.format(value, java.util.Locale.ENGLISH);
            case DATE -> DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(zone).format(Instant.ofEpochMilli(value));
        };
    }

    /** Pour les tests : vide le registre. */
    public static synchronized void clearForTests() {
        BOARDS.clear();
    }
}
