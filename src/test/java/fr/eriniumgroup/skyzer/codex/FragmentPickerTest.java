package fr.eriniumgroup.skyzer.codex;

import fr.eriniumgroup.skyzer.codex.loot.FragmentPicker;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FragmentPickerTest {

    private static final Map<String, Integer> WEIGHTS = Map.of("archives_skyzer", 1);
    private static final Map<String, Integer> SIZES = Map.of("archives_skyzer", 5);

    @Test
    void indexNonLuPrefere() {
        Set<String> read = Set.of("archives_skyzer#0", "archives_skyzer#1", "archives_skyzer#3", "archives_skyzer#4");
        assertEquals(Optional.of(Map.entry("archives_skyzer", 2)),
                FragmentPicker.pick(WEIGHTS, SIZES, read, new Random(1)));
    }

    @Test
    void toutLuUniforme() {
        Set<String> read = Set.of("archives_skyzer#0", "archives_skyzer#1", "archives_skyzer#2", "archives_skyzer#3",
                "archives_skyzer#4");
        assertTrue(FragmentPicker.pick(WEIGHTS, SIZES, read, new Random(1)).isPresent());
    }

    @Test
    void collectionInconnueIgnoree() {
        assertTrue(FragmentPicker.pick(Map.of("x", 1), Map.of(), Set.of(), new Random(1)).isEmpty());
    }
}
