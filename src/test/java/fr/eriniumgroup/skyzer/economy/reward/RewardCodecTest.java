package fr.eriniumgroup.skyzer.economy.reward;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RewardCodecTest {

    @BeforeAll
    static void types() {
        RewardTypes.registerBuiltins();
    }

    @Test
    void allerRetourDesCinqTypes() {
        for (String j : List.of("{\"type\":\"item\",\"item\":\"minecraft:bread\",\"count\":16}",
                "{\"type\":\"loot_table\",\"table\":\"minecraft:chests/simple_dungeon\",\"rolls\":2}",
                "{\"type\":\"eclats\",\"cents\":1000}", "{\"type\":\"xp\",\"points\":100}",
                "{\"type\":\"command\",\"command\":\"say {player}\"}")) {
            JsonElement e = JsonParser.parseString(j);
            Reward r = Reward.CODEC.parse(JsonOps.INSTANCE, e).getOrThrow(false, s -> fail(s));
            assertEquals(e.getAsJsonObject().get("type").getAsString(), r.type());
            JsonElement back = Reward.CODEC.encodeStart(JsonOps.INSTANCE, r).result().orElseThrow();
            assertEquals(r, Reward.CODEC.parse(JsonOps.INSTANCE, back).result().orElseThrow());
        }
    }

    @Test
    void refus() {
        for (String j : List.of("{\"type\":\"inconnu\"}", "{\"type\":\"eclats\",\"cents\":0}",
                "{\"type\":\"item\",\"item\":\"minecraft:bread\",\"count\":0}", "{\"type\":\"xp\"}",
                "{\"type\":\"loot_table\",\"table\":\"x:y\",\"rolls\":17}", "{\"type\":\"command\",\"command\":\"\"}",
                "{\"type\":\"eclats\",\"cents\":100000000000000}")) {
            assertTrue(Reward.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(j)).error().isPresent(), j);
        }
    }

    @Test
    void doublonRefuse() {
        assertThrows(IllegalStateException.class, () -> RewardTypes.register("item", ItemReward.CODEC));
    }
}
