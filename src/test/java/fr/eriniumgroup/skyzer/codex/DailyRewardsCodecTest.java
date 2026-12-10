package fr.eriniumgroup.skyzer.codex;

import fr.eriniumgroup.skyzer.codex.daily.DailyRewards;
import fr.eriniumgroup.skyzer.codex.daily.MissPolicy;
import fr.eriniumgroup.skyzer.codex.reward.CodexFragmentReward;
import fr.eriniumgroup.skyzer.economy.reward.RewardTypes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DailyRewardsCodecTest {

    @BeforeAll
    static void types() {
        RewardTypes.registerBuiltins();
        if (!RewardTypes.ids().contains("codex_fragment")) {
            RewardTypes.register("codex_fragment", CodexFragmentReward.CODEC);
        }
    }

    @Test
    void recompenseFragmentDuCodex() {
        DailyRewards r = DailyRewards.parse("{\"miss_policy\":\"reset\",\"tier_length\":7,\"days\":[{\"rewards\":"
                + "[{\"type\":\"codex_fragment\",\"collection\":\"a\",\"index\":2}]}]}");
        assertEquals(new CodexFragmentReward("a", Optional.of(2)), r.days().get(0).get(0));
        assertThrows(IllegalArgumentException.class, () -> DailyRewards.parse("{\"miss_policy\":\"reset\","
                + "\"tier_length\":7,\"days\":[{\"rewards\":[{\"type\":\"codex_fragment\",\"collection\":\"a\","
                + "\"index\":64}]}]}"));
    }

    @Test
    void defautSurVingtHuitJours() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/defaults/skyzer_beyond/daily_rewards.json")) {
            DailyRewards r = DailyRewards.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            assertEquals(28, r.cycle());
            assertEquals(MissPolicy.STEP_BACK, r.missPolicy());
            assertEquals(7, r.tierLength());
            assertEquals(2, r.days().get(6).size());
        }
    }

    @Test
    void recompenseIndisponibleRefuseeEnNommantLeJour() {
        DailyRewards r = DailyRewards.parse("{\"miss_policy\":\"reset\",\"tier_length\":7,\"days\":[{\"rewards\":[]},"
                + "{\"rewards\":[{\"type\":\"codex_fragment\",\"collection\":\"absente\"}]}]}");
        r.requireAvailable(reward -> true);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> r.requireAvailable(reward -> false));
        assertTrue(e.getMessage().startsWith("jour 2 :") && e.getMessage().contains("absente"), e.getMessage());
    }

    @Test
    void fichiersFautifsRefuses() {
        assertThrows(IllegalArgumentException.class,
                () -> DailyRewards.parse("{\"miss_policy\":\"reset\",\"tier_length\":7,\"days\":[]}"));
        assertThrows(IllegalArgumentException.class, () -> DailyRewards.parse(
                "{\"miss_policy\":\"autre\",\"tier_length\":7,\"days\":[{\"rewards\":[]}]}"));
        assertThrows(IllegalArgumentException.class, () -> DailyRewards.parse(
                "{\"miss_policy\":\"reset\",\"tier_length\":7,\"days\":[{\"rewards\":[{\"type\":\"inconnu\"}]}]}"));
    }
}
