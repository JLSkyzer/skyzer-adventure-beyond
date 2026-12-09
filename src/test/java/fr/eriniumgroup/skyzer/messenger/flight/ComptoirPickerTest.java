package fr.eriniumgroup.skyzer.messenger.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class ComptoirPickerTest {

    static final String OW = "minecraft:overworld";
    static final String NETHER = "minecraft:the_nether";
    static final String END = "minecraft:the_end";

    static final ToDoubleFunction<String> SCALES = dim -> dim.equals(NETHER) ? 8.0 : 1.0;

    @Test
    void memeDimensionPrioritaireMemeSiPlusLoin() {
        Waypoint ow = new Waypoint(OW, 5000, 64, 0);
        Waypoint nether = new Waypoint(NETHER, 10, 64, 0);
        Optional<Waypoint> r = ComptoirPicker.nearest(new Waypoint(OW, 0, 64, 0), 1, List.of(nether, ow), SCALES);
        assertEquals(Optional.of(ow), r);
    }

    @Test
    void sinonLePlusProcheAilleurs() {
        Waypoint nether = new Waypoint(NETHER, 100, 64, 0);
        Waypoint end = new Waypoint(END, 0, 64, 0);
        Optional<Waypoint> r = ComptoirPicker.nearest(new Waypoint(OW, 900, 64, 0), 1, List.of(end, nether), SCALES);
        assertEquals(Optional.of(nether), r);
    }

    @Test
    void lePlusProcheDeLaMemeDimension() {
        Waypoint proche = new Waypoint(OW, 100, 64, 0);
        Waypoint loin = new Waypoint(OW, -900, 64, 0);
        assertEquals(Optional.of(proche),
                ComptoirPicker.nearest(new Waypoint(OW, 0, 64, 0), 1, List.of(loin, proche), SCALES));
    }

    @Test
    void aucunComptoir() {
        assertTrue(ComptoirPicker.nearest(new Waypoint(OW, 0, 64, 0), 1, List.of(), SCALES).isEmpty());
    }
}
