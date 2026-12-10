package fr.eriniumgroup.skyzer.codex.daily;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.economy.reward.Reward;

import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/** {@code daily_rewards.json} : une liste de récompenses par jour du cycle. */
public record DailyRewards(MissPolicy missPolicy, int tierLength, List<List<Reward>> days) {

    public static final int MAX_DAYS = 56;
    public static final int MAX_TIER = 28;
    public static final int MAX_REWARDS_PER_DAY = 16;

    private static final Codec<MissPolicy> POLICY = Codec.STRING.comapFlatMap(s -> switch (s) {
        case "reset" -> DataResult.success(MissPolicy.RESET);
        case "step_back" -> DataResult.success(MissPolicy.STEP_BACK);
        default -> DataResult.error(() -> "miss_policy : « reset » ou « step_back » attendu : " + s);
    }, p -> p.name().toLowerCase(Locale.ROOT));

    private record Day(List<Reward> rewards) {
    }

    /** Construit à l'appel : les types de récompense doivent déjà être inscrits. */
    private static Codec<DailyRewards> codec() {
        Codec<Day> day = RecordCodecBuilder.create(i -> i.group(
                Reward.CODEC.listOf().fieldOf("rewards").forGetter(Day::rewards)).apply(i, Day::new));
        return RecordCodecBuilder.create(i -> i.group(
                POLICY.fieldOf("miss_policy").forGetter(DailyRewards::missPolicy),
                Codec.intRange(1, MAX_TIER).fieldOf("tier_length").forGetter(DailyRewards::tierLength),
                day.listOf().fieldOf("days").forGetter(d -> d.days().stream().map(Day::new).toList()))
                .apply(i, (policy, tier, days) -> new DailyRewards(policy, tier,
                        days.stream().map(d -> List.copyOf(d.rewards())).toList())));
    }

    public static DailyRewards parse(String json) {
        JsonElement root = JsonParser.parseString(json.startsWith("﻿") ? json.substring(1) : json);
        DataResult<DailyRewards> result = codec().parse(JsonOps.INSTANCE, root);
        DailyRewards rewards = result.result().orElseThrow(() -> new IllegalArgumentException(
                result.error().map(e -> e.message()).orElse("fichier invalide")));
        if (rewards.days().isEmpty() || rewards.days().size() > MAX_DAYS) {
            throw new IllegalArgumentException("« days » : 1 à " + MAX_DAYS + " jours attendus");
        }
        if (rewards.days().stream().anyMatch(d -> d.size() > MAX_REWARDS_PER_DAY)) {
            throw new IllegalArgumentException("« rewards » : " + MAX_REWARDS_PER_DAY + " récompenses au plus par jour");
        }
        return rewards;
    }

    /** Refuse (en nommant le jour) la première récompense que {@code available} dit impossible à donner. */
    public void requireAvailable(Predicate<Reward> available) {
        for (int i = 0; i < days.size(); i++) {
            for (Reward r : days.get(i)) {
                if (!available.test(r)) {
                    throw new IllegalArgumentException("jour " + (i + 1) + " : récompense indisponible : " + r);
                }
            }
        }
    }

    public int cycle() {
        return days.size();
    }
}
