package fr.eriniumgroup.skyzer.client.screens.loading;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FmlTomlRepairTest {

    @Test
    void remplaceLeFournisseur() {
        assertEquals("earlyWindowProvider = \"fmlearlywindow\"\nearlyWindowControl = true\n",
                FmlTomlRepair.repair("earlyWindowProvider = \"skyzer_beyond\"\nearlyWindowControl = true\n"));
    }

    @Test
    void sansLigneInchange() {
        String toml = "versionCheck = true\nearlyWindowControl = true\n";
        assertEquals(toml, FmlTomlRepair.repair(toml));
        String other = "earlyWindowProvider = \"autre\"\n";
        assertEquals(other, FmlTomlRepair.repair(other));
    }

    @Test
    void pasDeBom() {
        assertFalse(FmlTomlRepair.repair("﻿earlyWindowProvider = \"skyzer_beyond\"\n").startsWith("﻿"));
    }

    @Test
    void guillemetsSimples() {
        assertEquals("earlyWindowProvider=\"fmlearlywindow\"",
                FmlTomlRepair.repair("earlyWindowProvider='skyzer_beyond'"));
    }
}
