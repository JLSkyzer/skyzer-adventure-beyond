package fr.eriniumgroup.skyzer.protection.zone;

import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.*;

class ZoneRulesTest {

    @Test
    void etalJamaisContourne() {
        assertFalse(ZoneRules.bypass(true, ZoneFlag.NO_ETAL));
        assertTrue(ZoneRules.bypass(true, ZoneFlag.NO_BUILD));
        assertFalse(ZoneRules.bypass(false, ZoneFlag.NO_BUILD));
    }

    @Test
    void bordsInclus() {
        BoundingBox b = new BoundingBox(0, 0, 0, 10, 10, 10);
        assertTrue(ZoneRules.contains(b, 10, 10, 10));
        assertTrue(ZoneRules.contains(b, 0, 0, 0));
        assertFalse(ZoneRules.contains(b, 11, 0, 0));
        assertFalse(ZoneRules.contains(b, 0, -1, 0));
    }

    // Le codec de Zone (ResourceKey, BoundingBox) exige le bootstrap de Minecraft, impossible sous JUnit :
    // son aller-retour est vérifié par le GameTest SpawnGameTests.zoneCodecAllerRetour.
}
