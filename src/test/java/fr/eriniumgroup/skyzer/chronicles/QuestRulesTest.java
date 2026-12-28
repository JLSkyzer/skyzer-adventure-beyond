package fr.eriniumgroup.skyzer.chronicles;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestProgress;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestRules;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestStatus;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class QuestRulesTest {

    private static Quest quest(String extra, String mode, String... deps) {
        StringBuilder list = new StringBuilder();
        for (String d : deps) {
            list.append(list.length() == 0 ? "" : ",").append('"').append(d).append('"');
        }
        String json = "{\"id\":\"q\",\"title\":\"t\",\"description\":\"d\",\"icon\":{\"item\":\"minecraft:book\"},\"x\":0,\"y\":0,"
                + "\"objectives\":[{\"type\":\"checkbox\"}]," + extra + "\"dependencies\":{\"mode\":\"" + mode
                + "\",\"quests\":[" + list + "]}}";
        return Quest.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).result().orElseThrow();
    }

    private static QuestProgress completedAt(long ms) {
        QuestProgress p = new QuestProgress();
        p.ensureSize(1);
        p.counters[0] = 1;
        p.complete = true;
        p.completions = 1;
        p.lastCompletedAt = ms;
        return p;
    }

    @Test
    void sansDependanceEstDisponible() {
        assertEquals(QuestStatus.AVAILABLE, QuestRules.status(quest("", "all"), null, id -> false, 0));
    }

    @Test
    void ouSuffitDUneDependance() {
        assertTrue(QuestRules.dependenciesMet(quest("", "any", "a", "b"), "b"::equals));
    }

    @Test
    void etExigeToutes() {
        assertFalse(QuestRules.dependenciesMet(quest("", "all", "a", "b"), "b"::equals));
    }

    @Test
    void nombreChoisiDeDependances() {
        Quest q = Quest.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"id\":\"q\",\"title\":\"t\",\"description\":\"d\","
                + "\"icon\":{\"item\":\"minecraft:book\"},\"x\":0,\"y\":0,\"objectives\":[{\"type\":\"checkbox\"}],"
                + "\"dependencies\":{\"mode\":\"count\",\"count\":2,\"quests\":[\"a\",\"b\",\"c\"]}}")).result().orElseThrow();
        assertFalse(QuestRules.dependenciesMet(q, "b"::equals));
        assertTrue(QuestRules.dependenciesMet(q, id -> !id.equals("b")));
    }

    @Test
    void brouillonJamaisVisible() {
        assertEquals(QuestStatus.HIDDEN, QuestRules.status(quest("\"draft\":true,", "all"), null, id -> true, 0));
    }

    @Test
    void cacheeTantQueVerrouillee() {
        Quest hidden = quest("\"hidden_until_unlocked\":true,", "all", "a");
        assertEquals(QuestStatus.HIDDEN, QuestRules.status(hidden, null, id -> false, 0));
    }

    @Test
    void verrouilleeVisibleSiPasCachee() {
        assertEquals(QuestStatus.LOCKED, QuestRules.status(quest("", "all", "a"), null, id -> false, 0));
    }

    @Test
    void repetableEnAttenteDuDelai() {
        Quest q = quest("\"repeatable\":true,\"repeat_cooldown_seconds\":60,", "all");
        QuestProgress p = completedAt(1_000);
        assertEquals(QuestStatus.COOLDOWN, QuestRules.status(q, p, x -> true, 1_000 + 59_999));
        assertTrue(QuestRules.shouldRestart(q, p, 1_000 + 60_000));
    }

    @Test
    void repetableSansDelaiAttendQuandMeme() {
        Quest q = quest("\"repeatable\":true,", "all");
        QuestProgress p = completedAt(1_000);
        assertEquals(QuestStatus.COOLDOWN, QuestRules.status(q, p, x -> true, 1_000));
        assertTrue(QuestRules.shouldRestart(q, p, 1_000 + Quest.MIN_REPEAT_COOLDOWN * 1000));
    }

    @Test
    void compteurBorne() {
        assertEquals(10, QuestRules.add(8, 5, 10));
        assertEquals(0, QuestRules.add(0, -3, 10));
    }

    @Test
    void acteEstLeMaxBorne() {
        assertEquals(1, QuestRules.actOf(List.of()));
        assertEquals(3, QuestRules.actOf(List.of(quest("\"sets_act\":2,", "all"), quest("\"sets_act\":3,", "all"))));
    }
}
