package fr.eriniumgroup.skyzer.space.city.quarter;

import fr.eriniumgroup.skyzer.economy.reward.RewardTypes;
import fr.eriniumgroup.skyzer.space.city.quarter.riddle.Riddle;
import fr.eriniumgroup.skyzer.space.city.quarter.riddle.RiddleBook;
import fr.eriniumgroup.skyzer.space.city.quarter.riddle.Sky;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RiddleTest {

    private static String shipped(String name) throws IOException {
        try (InputStream in = RiddleTest.class.getResourceAsStream("/defaults/skyzer_beyond/city/" + name)) {
            assertNotNull(in, name);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void reponseSansAccentsNiCasse() {
        Riddle r = new Riddle("a", "market", Map.of("fr_fr", "?"), List.of("l'écho"), List.of(), List.of());
        assertTrue(r.check("  L’ÉCHO "));
        assertFalse(r.check("echo"));
        assertFalse(r.check(""));
        assertFalse(r.check("x".repeat(65)));
        assertFalse(r.check(List.of(0)));
    }

    @Test
    void suiteExacte() {
        Riddle r = new Riddle("b", "observatory", Map.of("en_us", "?"), List.of(), List.of(), List.of(2, 0, 1));
        assertTrue(r.check(List.of(2, 0, 1)));
        assertFalse(r.check(List.of(2, 1, 0)));
        assertFalse(r.check(List.of(2, 0)));
        assertFalse(r.check("2 0 1"));
        assertEquals("?", Riddle.text(r.question(), "fr_fr"), "repli sur l'anglais");
    }

    @Test
    void enigmesLivrees() throws IOException {
        List<String> errors = new ArrayList<>();
        List<Riddle> all = RiddleBook.parse(shipped("riddles.json"), errors);
        assertEquals(List.of(), errors);
        assertEquals(20, all.stream().filter(r -> r.quarter().equals("market") && !r.isSequence()).count());
        assertEquals(all.size(), all.stream().map(Riddle::id).distinct().count());
        all.forEach(r -> assertTrue(r.question().containsKey("fr_fr") && r.question().containsKey("en_us"), r.id()));
    }

    /** Chaque tirage du ciel est soluble : la suite se lit dans la question, et les étoiles proposées sont toutes différentes. */
    @Test
    void cielTireAuHasard() throws IOException {
        List<String> errors = new ArrayList<>();
        Sky sky = RiddleBook.sky(shipped("riddles.json"), errors).orElseThrow();
        assertEquals(List.of(), errors);
        assertTrue(sky.stars().size() >= 12);
        RandomSource random = RandomSource.create(7);
        Set<String> questions = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            Riddle r = sky.draw("observatory", random);
            questions.add(r.question().get("fr_fr"));
            assertEquals(4, r.sequence().stream().distinct().count());
            assertEquals(6, r.choices().stream().distinct().count());
            for (String lang : List.of("fr_fr", "en_us")) {
                int from = 0;
                for (int s : r.sequence()) {
                    String name = r.choices().get(s).get(lang);
                    String clue = sky.stars().stream().filter(x -> name.equals(x.name().get(lang))).findFirst().orElseThrow().clue().get(lang);
                    from = r.question().get(lang).indexOf(clue, from);
                    assertTrue(from >= 0, clue + " absent de " + r.question().get(lang));
                }
            }
            assertTrue(r.check(r.sequence()));
        }
        assertTrue(questions.size() > 150, "suites différentes : " + questions.size());
    }

    @Test
    void recompensesLivrees() throws IOException {
        RewardTypes.registerBuiltins();
        var rewards = CityFiles.parseRewards(shipped("quarters.json"));
        for (Quarter q : Quarter.values()) {
            if (q != Quarter.PALACE) {
                assertEquals(3, rewards.get(q).first().size(), q.id());
                assertEquals(2, rewards.get(q).repeat().size(), q.id());
            }
        }
    }
}
