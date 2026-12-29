package fr.eriniumgroup.skyzer.warehouse.craft;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LotsTest {

    private static Card.Part<String> p(String k, long n) {
        return new Card.Part<>(k, n);
    }

    @Test
    void unPetitLotSeReconnaitASonTempsDeTravail() {
        assertTrue(Lots.crumb(9, 0));
        assertFalse(Lots.crumb(16, 0));
        assertTrue(Lots.crumb(9, 10));
        assertFalse(Lots.crumb(9, 100)); // un four occupé un long moment : autant commencer
    }

    @Test
    void quatreFoursSePartagentUneCommande() {
        long left = 64;
        for (int free = 4; free > 0; free--) {
            assertEquals(16, Lots.share(left, free, 64));
            left -= 16;
        }
        assertEquals(0, left);
        assertEquals(3, Lots.share(10, 4, 64), "la part s'arrondit au-dessus : personne n'attend un reste");
        assertEquals(5, Lots.share(100, 1, 5), "jamais plus que la place du poste");
        assertEquals(0, Lots.share(0, 4, 64));
        assertEquals(4, Lots.share(4, 2, 64, 20), "quelques secondes de travail : un seul poste, un seul voyage");
        assertEquals(32, Lots.share(64, 2, 64, 20), "un gros travail se partage");
        assertEquals(2, Lots.share(4, 2, 64, 200), "une machine lente se partage");
    }

    @Test
    void lesLotsFontToujoursLeCompte() {
        Random r = new Random(4);
        for (int i = 0; i < 2000; i++) {
            long runs = 1 + r.nextInt(500), left = runs, given = 0;
            int free = 1 + r.nextInt(8);
            while (left > 0) {
                long n = Lots.share(left, 1 + r.nextInt(free), 1 + r.nextInt(64));
                assertTrue(n > 0 && n <= left);
                left -= n;
                given += n;
            }
            assertEquals(runs, given);
        }
    }

    @Test
    void unStockInsuffisantDitCeQuiManque() {
        Map<String, Long> needs = Map.of("planche", 4L, "fer", 1L);
        assertEquals(10, Lots.possible(Map.of("planche", 43L, "fer", 100L), needs));
        assertEquals(0, Lots.possible(Map.of("planche", 43L), needs));
        assertEquals(Map.of("planche", 213L), Lots.missing(Map.of("planche", 43L, "fer", 100L), needs, 64));
        assertEquals(Map.of(), Lots.missing(Map.of("planche", 4L, "fer", 1L), needs, 1));
    }

    @Test
    void leResteNeDescendJamaisSousZero() {
        assertEquals(6, Lots.left(64, 8, 32, 4));
        assertEquals(1, Lots.left(5, 4, 0, 4), "un tour entier pour un seul objet manquant");
        assertEquals(0, Lots.left(5, 3, 2, 4), "un lot à moitié ramassé ne relance rien");
        assertEquals(0, Lots.left(64, 80, 32, 4));
    }

    @Test
    void unPosteNePrendQueCeQuiTient() {
        assertEquals(144, Lots.holds(Map.of("planche", 4L), k -> 64, 9));
        assertEquals(2, Lots.holds(Map.of("lait", 3L, "sucre", 2L, "œuf", 1L, "blé", 3L), k -> k.equals("lait") ? 1 : 64, 9));
        assertEquals(3, Lots.holds(Map.of("épée", 3L), k -> 1, 9));
        assertEquals(0, Lots.holds(Map.of("épée", 10L), k -> 1, 9));
    }

    @Test
    void uneCarteDitCeQuIlFaut() {
        List<Card.Part<String>> grid = Arrays.asList(p("planche", 1), p("planche", 1), null, p("planche", 1), p("planche", 1), null, null, null, null);
        Card<String> table = new Card<>("", grid, List.of(p("établi", 1)));
        assertTrue(table.valid(64));
        assertEquals(Map.of("planche", 4L), table.needs());
        Card<String> bars = new Card<>("", grid, List.of(p("bâton", 4)));
        assertEquals(1, bars.runsFor(4));
        assertEquals(2, bars.runsFor(5));
        assertEquals(0, bars.runsFor(0));
    }

    @Test
    void uneCarteForgeeEstRefusee() {
        assertFalse(new Card<>("four", List.of(p("fer", 1)), List.<Card.Part<String>>of()).valid(64), "sans résultat");
        assertFalse(new Card<>("four", List.<Card.Part<String>>of(), List.of(p("fer", 1))).valid(64), "sans ingrédient");
        assertFalse(new Card<>("four", List.of(p("fer", -1)), List.of(p("fer", 1))).valid(64), "quantité négative");
        assertFalse(new Card<>("four", List.of(p("fer", 65)), List.of(p("fer", 1))).valid(64), "trop");
        assertFalse(new Card<>("", List.of(p("fer", 1)), List.of(p("fer", 1))).valid(64), "grille incomplète");
        assertFalse(new Card<>("", Arrays.asList(p("fer", 2), null, null, null, null, null, null, null, null), List.of(p("fer", 1))).valid(64), "deux objets dans une case");
    }

    @Test
    void uneRecetteAuHasardCompteEnEssais() {
        Card<String> washed = new Card<>("ventilateur", List.of(p("gravier", 1)), List.of(p("silex", 1)), .25);
        assertTrue(washed.valid(64) && washed.random());
        assertEquals(40, washed.runsFor(10));
        assertEquals(0, washed.runsFor(0));
        assertEquals(10, washed.expected(40));
        assertEquals(1, washed.expected(7));
        Card<String> gold = new Card<>("ventilateur", List.of(p("sable rouge", 1)), List.of(p("pépite", 3)), .125);
        assertEquals(3, gold.runsFor(1));
        assertEquals(24, gold.runsFor(9));
        assertFalse(new Card<>("four", List.of(p("fer", 1)), List.of(p("or", 1)), 0).valid(64), "jamais rien");
        assertFalse(new Card<>("four", List.of(p("fer", 1)), List.of(p("or", 1)), 1.5).valid(64), "plus que sûr");
    }

    @Test
    void unUstensileSeCompteUneSeuleFois() {
        List<Card.Part<String>> grid = Arrays.asList(p("marmite", 1), p("eau", 1), null, null, null, null, null, null, null);
        Card<String> soup = new Card<>("", grid, List.of(p("soupe", 1), p("marmite", 1)));
        assertEquals(Map.of("marmite", 1L), soup.kept());
        assertEquals(Map.of("marmite", 1L, "eau", 10L), soup.needs(10));
        assertEquals(Map.of("soupe", 1L), soup.gives());
        assertEquals(20, Lots.possible(Map.of("marmite", 1L, "eau", 20L), soup));
        assertEquals(0, Lots.possible(Map.of("eau", 20L), soup), "sans l'ustensile, rien");
    }
}
