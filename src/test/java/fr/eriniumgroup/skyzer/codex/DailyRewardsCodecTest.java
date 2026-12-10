package fr.eriniumgroup.skyzer.codex;

import fr.eriniumgroup.skyzer.codex.daily.DailyRewards;
import fr.eriniumgroup.skyzer.codex.daily.MissPolicy;
import fr.eriniumgroup.skyzer.economy.reward.RewardTypes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DailyRewardsCodecTest {

    @BeforeAll
    static void types() {
        RewardTypes.registerBuiltins();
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
    void fichiersFautifsRefuses() {
        assertThrows(IllegalArgumentException.class,
                () -> DailyRewards.parse("{\"miss_policy\":\"reset\",\"tier_length\":7,\"days\":[]}"));
        assertThrows(IllegalArgumentException.class, () -> DailyRewards.parse(
                "{\"miss_policy\":\"autre\",\"tier_length\":7,\"days\":[{\"rewards\":[]}]}"));
        assertThrows(IllegalArgumentException.class, () -> DailyRewards.parse(
                "{\"miss_policy\":\"reset\",\"tier_length\":7,\"days\":[{\"rewards\":[{\"type\":\"inconnu\"}]}]}"));
    }
}
