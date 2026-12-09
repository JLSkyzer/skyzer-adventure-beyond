package fr.eriniumgroup.skyzer.essentials.command;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EriniumCommandMappingTest {

    @Test
    void fichierAbsentCreeAvecDefautsEriniumEtNosRacines() {
        JsonObject o = JsonParser.parseString(EriniumCommandMapping.merge(null, List.of("home", "skz")).orElseThrow()).getAsJsonObject();
        assertEquals(1, o.get("formatVersion").getAsInt());
        assertEquals("minecraft", o.get("defaultModId").getAsString());
        assertEquals("worldedit", o.getAsJsonObject("prefixes").get("/").getAsString());
        JsonObject c = o.getAsJsonObject("commands");
        assertEquals("erinium_rank_renewed", c.get("rank").getAsString());
        assertEquals("skyzer_beyond", c.get("home").getAsString());
        assertEquals("skyzer_beyond", c.get("skz").getAsString());
    }

    @Test
    void entreeExistanteJamaisModifiee() {
        String in = "{\"formatVersion\":1,\"defaultModId\":\"minecraft\",\"prefixes\":{},\"commands\":{\"home\":\"autre\"}}";
        assertTrue(EriniumCommandMapping.merge(in, List.of("home")).isEmpty(), "rien à écrire");
    }

    @Test
    void ajoutSansToucherLeReste() {
        String in = "{\"formatVersion\":1,\"defaultModId\":\"minecraft\",\"prefixes\":{\"/\":\"worldedit\"},\"commands\":{\"rank\":\"erinium_rank_renewed\"}}";
        JsonObject c = JsonParser.parseString(EriniumCommandMapping.merge(in, List.of("warp")).orElseThrow()).getAsJsonObject().getAsJsonObject("commands");
        assertEquals("erinium_rank_renewed", c.get("rank").getAsString());
        assertEquals("skyzer_beyond", c.get("warp").getAsString());
    }

    @Test
    void jsonInvalideNeProduitRien() {
        assertTrue(EriniumCommandMapping.merge("{pas du json", List.of("home")).isEmpty());
    }
}
