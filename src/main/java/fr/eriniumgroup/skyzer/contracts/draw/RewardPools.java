package fr.eriniumgroup.skyzer.contracts.draw;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.contracts.gen.JsonRead;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.economy.reward.Reward;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/** {@code reward_pools/<ordre>.json} : objets (et autres récompenses) tirés au sort par le serveur. */
public final class RewardPools {

    public record Weighted(int weight, List<Reward> rewards) {}

    private final Map<SkyzerOrder, List<Weighted>> pools;

    public RewardPools(Map<SkyzerOrder, List<Weighted>> pools) {
        this.pools = new EnumMap<>(SkyzerOrder.class);
        this.pools.putAll(pools);
    }

    public static List<Weighted> parse(JsonElement root) {
        JsonObject o = JsonRead.object(root, "reward_pools");
        List<Weighted> out = new ArrayList<>();
        for (JsonElement e : JsonRead.array(o.get("entries"), "entries")) {
            JsonObject entry = JsonRead.object(e, "entries");
            List<Reward> rewards = new ArrayList<>();
            for (JsonElement r : JsonRead.array(entry.get("rewards"), "rewards")) {
                var parsed = Reward.CODEC.parse(JsonOps.INSTANCE, r);
                var error = parsed.error();
                if (error.isPresent()) {
                    throw new IllegalArgumentException("rewards : " + error.get().message());
                }
                rewards.add(parsed.result().orElseThrow());
            }
            out.add(new Weighted((int) JsonRead.integer(entry, "weight", 1, 1, 1_000_000), List.copyOf(rewards)));
        }
        return List.copyOf(out);
    }

    /** {@code rolls} tirages pondérés avec remise. */
    public List<Reward> roll(SkyzerOrder order, int rolls, RandomGenerator random) {
        List<Weighted> entries = pools.getOrDefault(order, List.of());
        List<Reward> out = new ArrayList<>();
        long total = entries.stream().mapToLong(Weighted::weight).sum();
        for (int i = 0; i < rolls && total > 0; i++) {
            long pick = random.nextLong(total);
            for (Weighted w : entries) {
                pick -= w.weight();
                if (pick < 0) {
                    out.addAll(w.rewards());
                    break;
                }
            }
        }
        return out;
    }
}
