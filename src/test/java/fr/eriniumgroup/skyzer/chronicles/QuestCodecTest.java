package fr.eriniumgroup.skyzer.chronicles;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.chronicles.model.Chapter;
import fr.eriniumgroup.skyzer.chronicles.model.DependencyMode;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.model.QuestShape;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QuestCodecTest {

    private static final String MINIMAL = "{\"id\":\"a\",\"title\":\"t\",\"description\":\"d\","
            + "\"icon\":{\"item\":\"minecraft:book\"},\"x\":0,\"y\":0,\"objectives\":[{\"type\":\"checkbox\"}]}";

    private static Quest decodeQuest(String json) {
        return Quest.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).result().orElseThrow();
    }

    private static boolean questError(String json) {
        return Quest.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).error().isPresent();
    }

    @Test
    void valeursParDefaut() {
        Quest q = decodeQuest(MINIMAL);
        assertEquals(QuestShape.SQUARE, q.shape());
        assertEquals("#1D9E75", q.color());
        assertEquals(DependencyMode.ALL, q.dependencies().mode());
        assertFalse(q.repeatable());
    }

    @Test
    void allerRetour() {
        Quest q = decodeQuest(MINIMAL);
        assertEquals(q, Quest.CODEC.parse(JsonOps.INSTANCE, Quest.CODEC.encodeStart(JsonOps.INSTANCE, q).result().orElseThrow())
                .result().orElseThrow());
    }

    @Test
    void couleurInvalideRefusee() {
        assertTrue(questError(MINIMAL.replace("\"x\"", "\"color\":\"vert\",\"x\"")));
    }

    @Test
    void sansObjectifRefusee() {
        assertTrue(questError(MINIMAL.replace("[{\"type\":\"checkbox\"}]", "[]")));
    }

    @Test
    void dependancesOu() {
        Quest q = decodeQuest(MINIMAL.replace("\"x\"", "\"dependencies\":{\"mode\":\"any\",\"quests\":[\"b\"]},\"x\""));
        assertEquals(DependencyMode.ANY, q.dependencies().mode());
    }

    @Test
    void chapitreActeHorsBornesRefuse() {
        String json = "{\"id\":\"c\",\"title\":\"t\",\"description\":\"d\",\"icon\":{\"item\":\"minecraft:book\"},"
                + "\"group\":\"acte_1\",\"act\":4}";
        assertTrue(Chapter.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).error().isPresent());
    }
}
