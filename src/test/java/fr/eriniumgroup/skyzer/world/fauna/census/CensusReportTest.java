package fr.eriniumgroup.skyzer.world.fauna.census;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CensusReportTest {

    @Test
    void separeNosMobsDesAutres() {
        CensusReport r = new CensusReport();
        r.add("monster", "minecraft");
        r.add("monster", "skyzer_beyond");
        r.add("creature", "create");
        assertEquals(1, r.count("monster", true));
        assertEquals(1, r.count("monster", false));
        assertEquals(0, r.count("ambient", false));
        assertEquals("20,1,1,1,0,0,0", r.toCsvLine(20));
    }
}
