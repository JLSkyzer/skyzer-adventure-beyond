package fr.eriniumgroup.skyzer.vigie;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** Filtre, tri (quantité décroissante) et pagination du contenu d'un réseau. */
public final class StockPaging {

    public static final int PAGE_SIZE = 30;

    private static final Comparator<StockEntry> ORDER = Comparator.comparingLong(StockEntry::count).reversed()
            .thenComparing(StockEntry::item);

    private StockPaging() {}

    public static List<StockEntry> page(Stream<StockEntry> entries, String filter, int page, int pageSize) {
        String needle = fr.eriniumgroup.skyzer.vigie.logic.SearchText.normalize(filter);
        return entries.filter(e -> e.count() > 0 && ItemNames.matches(e.item(), needle))
                .sorted(ORDER)
                .skip((long) Math.max(0, page) * pageSize)
                .limit(pageSize)
                .toList();
    }
}
