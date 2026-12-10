package fr.eriniumgroup.skyzer.space.city.quarter;

import fr.eriniumgroup.skyzer.space.city.quarter.riddle.Riddle;
import fr.eriniumgroup.skyzer.space.city.quarter.riddle.RiddleBook;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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
        assertEquals(3, all.stream().filter(r -> r.quarter().equals("market") && !r.isSequence()).count());
        assertEquals(2, all.stream().filter(r -> r.quarter().equals("observatory") && r.isSequence()).count());
        all.forEach(r -> assertTrue(r.question().containsKey("fr_fr") && r.question().containsKey("en_us"), r.id()));
    }

    @Test
    void recompensesLivrees() throws IOException {
        var rewards = CityFiles.parseRewards(shipped("quarters.json"));
        for (Quarter q : Quarter.values()) {
            if (q != Quarter.PALACE) {
                assertEquals(3, rewards.get(q).first().size(), q.id());
                assertEquals(2, rewards.get(q).repeat().size(), q.id());
            }
        }
    }
}
