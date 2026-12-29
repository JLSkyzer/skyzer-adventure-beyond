package fr.eriniumgroup.skyzer.warehouse.craft.smart;

import fr.eriniumgroup.skyzer.warehouse.craft.Card;
import fr.eriniumgroup.skyzer.warehouse.craft.smart.Planner.Outcome;
import fr.eriniumgroup.skyzer.warehouse.craft.smart.Planner.Plan;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlannerTest {

    private final Map<String, List<Way<String>>> ways = new HashMap<>();

    /** {@code way("four", "3 verre", "1 sable|sable rouge")} : la barre sépare des variantes. */
    private void way(String machine, String out, String... in) {
        List<Way.Need<String>> needs = new ArrayList<>();
        for (String s : in) {
            needs.add(new Way.Need<>(Arrays.asList(s.substring(s.indexOf(' ') + 1).split("\\|")), n(s)));
        }
        String key = out.substring(out.indexOf(' ') + 1);
        ways.computeIfAbsent(key, k -> new ArrayList<>()).add(new Way<>(machine, needs, List.of(new Card.Part<>(key, n(out)))));
    }

    private static long n(String s) {
        return Long.parseLong(s.substring(0, s.indexOf(' ')));
    }

    private Plan<String> plan(String goal, long n, Map<String, Long> stock, String... banned) {
        return new Planner<String>(k -> ways.getOrDefault(k, List.of()), w -> !w.machine().equals("absente"), Set.of(banned), k -> k.startsWith("rare") ? 2 : k.startsWith("vendu") ? 0 : 1).plan(goal, n, stock);
    }

    private static List<String> steps(Plan<String> p) {
        return p.steps().stream().map(s -> s.card().result().key() + " x" + s.runs()).toList();
    }

    /** Rejoue le plan dans l'ordre : chaque étape doit trouver ses ingrédients, et le total sortir. */
    private static void holds(Plan<String> p, String goal, long n, Map<String, Long> stock) {
        Map<String, Long> have = new HashMap<>(stock);
        long before = have.getOrDefault(goal, 0L);
        p.steps().forEach(s -> {
            s.card().needs().forEach((k, c) -> {
                have.merge(k, -c * s.runs(), Long::sum);
                assertTrue(have.get(k) >= 0, "il manque " + k + " à l'étape " + s.card().result().key());
            });
            s.card().gives().forEach((k, c) -> have.merge(k, c * s.runs(), Long::sum));
        });
        assertTrue(have.getOrDefault(goal, 0L) >= before + n, "pas assez de " + goal);
    }

    @Test
    void troisEtapesDansLOrdre() {
        way("scie", "4 planche", "1 bois");
        way("table", "4 baton", "2 planche");
        way("table", "1 echelle", "7 baton");
        Map<String, Long> stock = Map.of("bois", 10L);
        Plan<String> p = plan("echelle", 2, stock);
        assertEquals(Outcome.OK, p.outcome());
        assertEquals(List.of("planche x2", "baton x4", "echelle x2"), steps(p));
        assertEquals(Map.of("bois", 2L), p.taken());
        holds(p, "echelle", 2, stock);
    }

    @Test
    void unUstensileRenduNeSeCompteQuUneFois() {
        for (String dish : List.of("soupe", "riz")) {
            ways.put(dish, List.of(new Way<>("", java.util.stream.Stream.concat(java.util.stream.Stream.of(new Way.Need<>(List.of("marmite"), 1, true), new Way.Need<>(List.of("eau"), 1)),
                    java.util.stream.Stream.generate(() -> (Way.Need<String>) null).limit(7)).toList(), List.of(new Card.Part<>(dish, 1)))));
        }
        Plan<String> p = plan("soupe", 64, Map.of("marmite", 1L, "eau", 64L));
        assertEquals(Outcome.OK, p.outcome());
        assertEquals(Map.of("marmite", 1L, "eau", 64L), p.taken());
        way("table", "1 festin", "8 soupe", "8 riz");
        assertEquals(Map.of("marmite", 1L, "eau", 16L), plan("festin", 1, Map.of("marmite", 1L, "eau", 64L)).taken());
    }

    @Test
    void leStockDejaFaitEvitedesEtapes() {
        way("scie", "4 planche", "1 bois");
        way("table", "4 baton", "2 planche");
        Plan<String> p = plan("baton", 4, Map.of("bois", 10L, "planche", 2L));
        assertEquals(List.of("baton x1"), steps(p));
    }

    @Test
    void lePlusCourtGagne() {
        way("table", "1 plaque", "1 lingot", "1 marteau");
        way("table", "1 marteau", "3 lingot");
        way("presse", "1 plaque", "1 lingot");
        Plan<String> p = plan("plaque", 5, Map.of("lingot", 100L));
        assertEquals(List.of("plaque x5"), steps(p));
        assertEquals("presse", p.steps().get(0).card().machine());
    }

    @Test
    void lePlusAbondantGagne() {
        way("four", "1 verre", "1 sable|sable rouge");
        assertEquals(Map.of("sable rouge", 3L), plan("verre", 3, Map.of("sable", 5L, "sable rouge", 50L)).taken());
        way("table", "1 torche", "1 charbon");
        way("table", "1 torche", "1 suie");
        assertEquals(Map.of("suie", 3L), plan("torche", 3, Map.of("charbon", 5L, "suie", 50L)).taken());
    }

    @Test
    void uneBoucleNeTournePas() {
        way("table", "1 bloc", "9 lingot");
        way("table", "9 lingot", "1 bloc");
        assertEquals(Outcome.MISSING, plan("lingot", 9, Map.of()).outcome());
        assertEquals(Map.of("bloc", 1L), plan("lingot", 9, Map.of()).missing());
        assertEquals(Outcome.OK, plan("lingot", 9, Map.of("bloc", 1L)).outcome());
        way("table", "2 levain", "1 levain", "1 farine");
        assertEquals(Outcome.NO_WAY, plan("levain", 2, Map.of("farine", 9L)).outcome());
    }

    @Test
    void ceQuiManqueNestPasLaFormeCompacte() {
        way("table", "1 bloc", "9 lingot");
        way("table", "9 lingot", "1 bloc");
        way("table", "1 lingot", "9 pepite");
        way("table", "9 pepite", "1 lingot");
        way("table", "1 pioche", "3 lingot", "2 baton");
        Map<String, Long> stock = Map.of("baton", 9L);
        assertEquals(Map.of("lingot", 3L), plan("pioche", 1, stock).missing());
        assertEquals(List.of("pioche x1"), steps(plan("pioche", 1, stock)));
        // un détour de plus : le bloc se plie en plaque, la plaque redonne des lingots
        way("presse", "1 plaque", "1 bloc");
        way("scie", "9 lingot", "1 plaque");
        assertEquals(Map.of("lingot", 3L), plan("pioche", 1, stock).missing());
        assertEquals(Outcome.OK, plan("pioche", 1, Map.of("baton", 9L, "bloc", 1L)).outcome());
        way("four", "1 lingot", "1 minerai");
        assertEquals(Map.of("minerai", 3L), plan("pioche", 1, stock).missing());
        assertEquals(Map.of("minerai", 9L), plan("lingot", 9, stock).missing());
    }

    @Test
    void ceQuiManqueEstLePlusSimpleATrouver() {
        way("four", "1 lingot", "1 rare minerai|minerai");
        way("four", "1 lingot", "1 rare poudre");
        way("table", "1 pioche", "3 lingot");
        assertEquals(Map.of("minerai", 3L), plan("pioche", 1, Map.of()).missing());
        way("table", "1 seau", "3 vendu fer");
        way("four", "1 vendu fer", "1 minerai");
        assertEquals(Map.of("vendu fer", 3L), plan("seau", 1, Map.of()).missing());
        way("table", "1 epee", "2 acier");
        way("four", "1 acier", "1 rare poudre");
        assertEquals(Map.of("acier", 2L), plan("epee", 1, Map.of()).missing());
        assertEquals(Outcome.OK, plan("epee", 1, Map.of("rare poudre", 2L)).outcome());
    }

    @Test
    void leStockNeSertPasDeuxFois() {
        way("table", "1 tige", "2 fer");
        way("table", "1 vis", "2 fer");
        way("table", "1 moteur", "1 tige", "1 vis");
        assertEquals(Outcome.OK, plan("moteur", 1, Map.of("fer", 4L)).outcome());
        Plan<String> p = plan("moteur", 1, Map.of("fer", 3L));
        assertEquals(Outcome.MISSING, p.outcome());
        assertEquals(Map.of("fer", 1L), p.missing());
    }

    @Test
    void lInterditNestJamaisPris() {
        way("table", "1 boite", "1 chene|bouleau");
        assertEquals(Map.of("bouleau", 1L), plan("boite", 1, Map.of("chene", 90L, "bouleau", 1L), "chene").taken());
        assertEquals(Outcome.NO_WAY, plan("boite", 1, Map.of("chene", 90L, "bouleau", 1L), "chene", "bouleau").outcome());
    }

    @Test
    void leSurplusSert() {
        way("scie", "4 planche", "1 bois");
        way("table", "1 table", "3 planche");
        way("table", "1 bol", "1 planche");
        way("table", "1 cuisine", "1 table", "1 bol");
        Map<String, Long> stock = Map.of("bois", 1L);
        Plan<String> p = plan("cuisine", 1, stock);
        assertEquals(Outcome.OK, p.outcome());
        holds(p, "cuisine", 1, stock);
    }

    @Test
    void lesMemesEtapesSeRegroupentAvantLeurUsage() {
        way("scie", "1 planche", "1 bois");
        way("ferme", "1 bois", "1 graine");
        way("table", "1 caisse", "2 planche");
        way("table", "1 rayon", "2 planche");
        way("table", "1 meuble", "1 caisse", "1 rayon");
        Map<String, Long> stock = Map.of("bois", 2L, "graine", 9L);
        Plan<String> p = plan("meuble", 1, stock);
        assertEquals(Outcome.OK, p.outcome());
        assertEquals(1, p.steps().stream().filter(s -> s.card().result().key().equals("planche")).count());
        holds(p, "meuble", 1, stock);
    }

    @Test
    void machineAbsenteEtObjetInconnu() {
        way("absente", "1 puce", "1 silicium");
        assertEquals(Outcome.NO_WAY, plan("puce", 1, Map.of("silicium", 9L)).outcome());
        assertEquals(Outcome.NO_WAY, plan("rien", 1, Map.of()).outcome());
        way("table", "1 radio", "2 puce");
        Plan<String> p = plan("radio", 1, Map.of("silicium", 9L));
        assertEquals(Map.of("puce", 2L), p.missing());
    }

    @Test
    void cinqMilleRecettesRestentRapides() {
        java.util.Random r = new java.util.Random(7);
        for (int i = 100; i < 5100; i++) {
            way("table", "1 o" + i, "1 o" + r.nextInt(i), "2 o" + r.nextInt(i), "1 o" + r.nextInt(i) + "|o" + r.nextInt(i));
        }
        Map<String, Long> stock = new HashMap<>();
        for (int i = 0; i < 100; i++) {
            stock.put("o" + i, 1_000_000L);
        }
        plan("o4000", 1, stock);
        long t = System.nanoTime();
        int ok = 0;
        for (int i = 0; i < 20; i++) {
            String goal = "o" + (5000 + i);
            Plan<String> p = plan(goal, 3, stock);
            if (p.outcome() == Outcome.OK) {
                ok++;
                holds(p, goal, 3, stock);
            }
        }
        double ms = (System.nanoTime() - t) / 1e6 / 20;
        System.out.println("plan moyen : " + ms + " ms, " + ok + " réussis sur 20");
        assertTrue(ms < 50, "trop lent : " + ms + " ms");
    }

    @Test
    void uneRechercheSansFinSArrete() {
        for (int i = 0; i < 40; i++) {
            for (int j = 0; j < 8; j++) {
                way("table", "1 n" + i, "1 n" + (i * 7 + j * 3 + 1) % 40, "1 n" + (i * 5 + j * 11 + 2) % 40, "1 vide");
            }
        }
        long t = System.nanoTime();
        Plan<String> p = plan("n0", 1, Map.of());
        assertTrue(p.outcome() != Outcome.OK);
        assertTrue((System.nanoTime() - t) / 1e6 < 2000);
    }

    /** Une façon qui ne réussit que parfois. */
    private void luck(String machine, String out, double odds, String in) {
        String key = out.substring(out.indexOf(' ') + 1);
        ways.computeIfAbsent(key, k -> new ArrayList<>()).add(new Way<>(machine, List.of(new Way.Need<>(List.of(in.substring(in.indexOf(' ') + 1)), n(in))), List.of(), List.of(new Way.Luck<>(key, n(out), odds))));
    }

    @Test
    void auHasardIlPrevoitAssezDEssais() {
        luck("ventilateur", "1 silex", .25, "1 gravier");
        Plan<String> p = plan("silex", 5, Map.of("gravier", 100L));
        assertEquals(Outcome.OK, p.outcome());
        assertEquals(List.of("silex x20"), steps(p));
        assertEquals(.25, p.steps().get(0).card().odds());
        assertEquals(Map.of("gravier", 20L), p.taken());
    }

    @Test
    void leSurPasseAvantLeHasard() {
        luck("ventilateur", "1 silex", .25, "1 gravier");
        way("meule", "1 silex", "1 gravier");
        assertEquals(List.of("silex x5"), steps(plan("silex", 5, Map.of("gravier", 100L))));
    }

    @Test
    void uneFaconReconnaitSesIngredients() {
        Way<String> w = new Way<>("cuve", List.of(new Way.Need<>(List.of("cuivre", "cuivre brut"), 2), new Way.Need<>(List.of("zinc"), 1)), List.of(new Card.Part<>("laiton", 2)));
        assertTrue(w.takes(Map.of("cuivre", 2L, "zinc", 1L)));
        assertTrue(!w.takes(Map.of("cuivre", 1L, "zinc", 1L)));
        assertTrue(!w.takes(Map.of("cuivre", 2L)));
        assertTrue(!w.takes(Map.of("cuivre", 2L, "zinc", 1L, "terre", 1L)));
    }
}
