package fr.eriniumgroup.skyzer.economy.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.Encoder;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/** Registre des types de récompense : le champ {@code type} choisit le codec. */
public final class RewardTypes {

    private static final Map<String, Codec<? extends Reward>> CODECS = new ConcurrentHashMap<>();

    public static final Codec<Reward> CODEC = Codec.STRING.dispatch("type", Reward::type, RewardTypes::codecOf);

    private RewardTypes() {}

    public static void register(String type, Codec<? extends Reward> codec) {
        if (CODECS.putIfAbsent(type, codec) != null) {
            throw new IllegalStateException("type de récompense déjà enregistré : " + type);
        }
    }

    @SuppressWarnings("unchecked")
    private static Codec<? extends Reward> codecOf(String type) {
        Codec<? extends Reward> c = CODECS.get(type);
        if (c != null) {
            return c;
        }
        String msg = "type de récompense inconnu : " + type;
        return Codec.of(Encoder.error(msg), Decoder.error(msg));
    }

    /** Les types connus (listés par les éditeurs). */
    public static java.util.Set<String> ids() {
        return java.util.Set.copyOf(CODECS.keySet());
    }

    /** Idempotent. */
    public static synchronized void registerBuiltins() {
        if (!CODECS.containsKey("item")) {
            register("item", ItemReward.CODEC);
            register("loot_table", LootTableReward.CODEC);
            register("eclats", EclatsReward.CODEC);
            register("xp", XpReward.CODEC);
            register("command", CommandReward.CODEC);
        }
    }

    static DataResult<Long> positiveCents(long v) {
        return v >= 1 && v <= fr.eriniumgroup.skyzer.economy.Money.MAX_CENTS ? DataResult.success(v)
                : DataResult.error(() -> "montant hors limites : " + v);
    }

    /** Champ facultatif strict : absent → défaut, présent mais invalide → erreur (le champ de DFU 1.20.1 l'avale). */
    static <T> MapCodec<T> strict(Codec<T> codec, String name, T def) {
        return new MapCodec<>() {
            @Override
            public <O> Stream<O> keys(DynamicOps<O> ops) {
                return Stream.of(ops.createString(name));
            }

            @Override
            public <O> DataResult<T> decode(DynamicOps<O> ops, MapLike<O> input) {
                O v = input.get(name);
                return v == null ? DataResult.success(def) : codec.parse(ops, v);
            }

            @Override
            public <O> RecordBuilder<O> encode(T input, DynamicOps<O> ops, RecordBuilder<O> prefix) {
                return prefix.add(name, codec.encodeStart(ops, input));
            }
        };
    }
}
