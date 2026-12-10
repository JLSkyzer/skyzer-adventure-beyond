package fr.eriniumgroup.skyzer.exchange.directory;

import org.jetbrains.annotations.Nullable;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

/** Recherche dans l'annuaire (logique pure) : insensible à la casse et aux accents, paginée. */
public final class DirectorySearch {

    public enum Sort { PRICE_ASC, PRICE_DESC, RECENT, DISTANCE }

    /** Position du demandeur, lue par le serveur. */
    public record Origin(String dimId, int x, int z) {}

    /** {@code itemIds} : objets dont le nom dans la langue du joueur contient le texte (résolus par son jeu). */
    public record Criteria(@Nullable String itemText, @Nullable Long maxPriceCents, @Nullable String ownerText,
                           @Nullable String dimId, @Nullable Origin origin, @Nullable Integer radius, Sort sort,
                           Set<String> itemIds) {}

    /** {@code distance} : horizontale, arrondie au bloc ; {@code null} sans origine ou dans une autre dimension. */
    public record Row(DirectoryEntry entry, DirectoryEntry.Listing listing, @Nullable Integer distance) {}

    public record Page(List<Row> rows, int page, int totalPages, int total) {}

    private DirectorySearch() {}

    private static final Pattern MARKS = Pattern.compile("\\p{M}");

    public static String normalize(String s) {
        // Un texte déjà en ASCII (identifiants, la plupart des noms) n'a pas d'accent à retirer.
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) >= 128) {
                s = MARKS.matcher(Normalizer.normalize(s, Normalizer.Form.NFD)).replaceAll("");
                break;
            }
        }
        return s.toLowerCase(Locale.ROOT).strip();
    }

    private static boolean has(String haystack, String needle) {
        return normalize(haystack).contains(needle);
    }

    public static Page search(List<DirectoryEntry> all, Criteria c, int page, int pageSize, Function<String, String> names) {
        String item = c.itemText() == null ? "" : normalize(c.itemText());
        String owner = c.ownerText() == null ? "" : normalize(c.ownerText());
        Origin from = c.origin();
        Integer radius = from == null ? null : c.radius();
        List<Row> rows = new ArrayList<>();
        for (DirectoryEntry e : all) {
            if (c.dimId() != null && !c.dimId().isEmpty() && !c.dimId().equals(e.dimId())
                    || !owner.isEmpty() && !has(e.ownerName(), owner)) {
                continue;
            }
            Integer distance = null;
            double exact = Double.MAX_VALUE;
            if (from != null && from.dimId().equals(e.dimId())) {
                double dx = (double) e.pos().getX() - from.x(), dz = (double) e.pos().getZ() - from.z();
                exact = Math.sqrt(dx * dx + dz * dz);
                distance = (int) Math.round(exact);
            }
            if (radius != null && exact > radius) {
                continue;
            }
            boolean stallMatches = !item.isEmpty() && has(e.stallName(), item);
            for (DirectoryEntry.Listing l : e.listings()) {
                if (c.maxPriceCents() != null && l.pricePerLotCents() > c.maxPriceCents()) {
                    continue;
                }
                if (!item.isEmpty() && !stallMatches && !c.itemIds().contains(l.itemId()) && !has(l.itemId(), item)
                        && !has(names.apply(l.itemName()), item)) {
                    continue;
                }
                rows.add(new Row(e, l, distance));
            }
        }
        rows.sort(order(c.sort(), from));
        int size = Math.max(1, pageSize);
        int pages = Math.max(1, (rows.size() + size - 1) / size);
        int at = Math.max(0, Math.min(page, pages - 1));
        int start = Math.min(rows.size(), at * size);
        return new Page(List.copyOf(rows.subList(start, Math.min(rows.size(), start + size))), at, pages, rows.size());
    }

    private static Comparator<Row> order(Sort sort, @Nullable Origin from) {
        // Prix à l'unité : des lots de tailles différentes se comparent.
        Comparator<Row> price = (a, b) -> Long.compare(a.listing().pricePerLotCents() * Math.max(1, b.listing().lotSize()),
                b.listing().pricePerLotCents() * Math.max(1, a.listing().lotSize()));
        Comparator<Row> chosen = switch (sort) {
            case PRICE_ASC -> price;
            case PRICE_DESC -> price.reversed();
            case RECENT -> Comparator.<Row>comparingLong(r -> r.entry().updatedAt()).reversed();
            case DISTANCE -> from == null ? price
                    : Comparator.<Row>comparingInt(r -> r.distance() == null ? 1 : 0)
                    .thenComparingInt(r -> r.distance() == null ? 0 : r.distance())
                    .thenComparing(r -> r.distance() == null ? r.entry().dimId() : "")
                    .thenComparing(price);
        };
        return chosen.thenComparing(r -> r.entry().dimId()).thenComparingLong(r -> r.entry().pos().asLong());
    }
}
