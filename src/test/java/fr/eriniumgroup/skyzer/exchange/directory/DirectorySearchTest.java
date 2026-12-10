package fr.eriniumgroup.skyzer.exchange.directory;

import fr.eriniumgroup.skyzer.exchange.stall.OfferMode;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class DirectorySearchTest {

    private static final String OVER = "minecraft:overworld";
    private static final String NETHER = "minecraft:the_nether";

    private static DirectoryEntry stall(String dim, int x, String owner, String name, String item, int lot, long price) {
        return new DirectoryEntry(dim, new BlockPos(x, 64, 0), UUID.randomUUID(), owner, name,
                List.of(new DirectoryEntry.Listing(item, "item." + item.replace(':', '.'), lot, price, OfferMode.SELL, 3)),
                x);
    }

    private static final List<DirectoryEntry> ALL = List.of(
            stall(OVER, 100, "Alice", "Forge d'Été", "minecraft:iron_ingot", 4, 400),
            stall(OVER, 10, "Bob", "", "minecraft:gold_ingot", 1, 90),
            stall(NETHER, 5, "Carl", "", "minecraft:iron_ingot", 1, 50));

    private static DirectorySearch.Page search(String item, Long max, String owner, String dim, Integer radius,
                                               DirectorySearch.Sort sort, int page, int size) {
        var c = new DirectorySearch.Criteria(item, max, owner, dim, new DirectorySearch.Origin(OVER, 0, 0), radius, sort,
                Set.of());
        return DirectorySearch.search(ALL, c, page, size,
                key -> key.equals("item.minecraft.iron_ingot") ? "Lingot de fer" : key);
    }

    @Test
    void texteSansAccentsNiCasse() {
        assertEquals(2, search("LINGOT DE", null, "", "", null, DirectorySearch.Sort.PRICE_ASC, 0, 20).total());
        assertEquals(1, search("ete", null, "", "", null, DirectorySearch.Sort.PRICE_ASC, 0, 20).total());
        assertEquals(1, search("", null, "ali", "", null, DirectorySearch.Sort.PRICE_ASC, 0, 20).total());
    }

    @Test
    void trisParPrixUnitaireEtDistance() {
        var price = search("", null, "", "", null, DirectorySearch.Sort.PRICE_ASC, 0, 20).rows();
        assertEquals("Carl", price.get(0).entry().ownerName());
        assertEquals("Bob", price.get(1).entry().ownerName());
        var near = search("", null, "", "", null, DirectorySearch.Sort.DISTANCE, 0, 20).rows();
        assertEquals("Bob", near.get(0).entry().ownerName());
        assertEquals("Alice", near.get(1).entry().ownerName());
        assertNull(near.get(2).distance());
    }

    @Test
    void filtresEtPagination() {
        assertEquals(1, search("", null, "", "", 50, DirectorySearch.Sort.RECENT, 0, 20).total());
        assertEquals(2, search("", 100L, "", "", null, DirectorySearch.Sort.RECENT, 0, 20).total());
        assertEquals(1, search("", null, "", NETHER, null, DirectorySearch.Sort.RECENT, 0, 20).total());
        var last = search("", null, "", "", null, DirectorySearch.Sort.RECENT, 99, 2);
        assertEquals(2, last.totalPages());
        assertEquals(1, last.page());
        assertEquals(1, last.rows().size());
    }

    /** Mesure de référence (§17) : 1 000 Étals de 12 offres. Le chiffre est écrit dans la sortie du test. */
    @Test
    void mesureMilleEtals() {
        List<DirectoryEntry.Listing> listings = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            listings.add(new DirectoryEntry.Listing("minecraft:iron_ingot", "item.minecraft.iron_ingot", i + 1, 100 + i,
                    OfferMode.SELL, 5));
        }
        List<DirectoryEntry> all = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            all.add(new DirectoryEntry(OVER, new BlockPos(i, 64, 0), UUID.randomUUID(), "Vendeur" + i, "", listings, i));
        }
        for (String text : new String[]{"", "fer"}) {
            var c = new DirectorySearch.Criteria(text, null, "", "", null, null, DirectorySearch.Sort.PRICE_ASC, Set.of());
            for (int i = 0; i < 20; i++) {
                DirectorySearch.search(all, c, 0, 20, key -> "Lingot de fer");
            }
            long start = System.nanoTime();
            for (int i = 0; i < 100; i++) {
                assertEquals(12_000, DirectorySearch.search(all, c, 0, 20, key -> "Lingot de fer").total());
            }
            System.out.println("DIRECTORY_SEARCH texte=" + text + " avg=" + (System.nanoTime() - start) / 100 / 1e6 + " ms");
        }
    }
}
