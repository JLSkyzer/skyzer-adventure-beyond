package fr.eriniumgroup.skyzer.chronicles.model;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Briques de codec strictes : un champ facultatif présent mais invalide est une erreur (celui de DFU 1.20.1
 * l'avale et prend le défaut, ce qui perdrait la saisie du staff à la réécriture).
 */
public final class ChronicleCodecs {

    private static final Pattern COLOR = Pattern.compile("#[0-9a-fA-F]{6}");

    public static final Codec<String> ID = Codec.STRING.comapFlatMap(
            s -> ChronicleIds.valid(s) ? DataResult.success(s) : DataResult.error(() -> "identifiant invalide : " + s), s -> s);

    public static final Codec<String> COLOR_CODEC = Codec.STRING.comapFlatMap(
            s -> COLOR.matcher(s).matches() ? DataResult.success(s) : DataResult.error(() -> "couleur invalide : " + s), s -> s);

    /** NBT écrit en SNBT (les types numériques seraient perdus en JSON). */
    public static final Codec<CompoundTag> SNBT = Codec.STRING.comapFlatMap(s -> {
        try {
            return DataResult.success(TagParser.parseTag(s));
        } catch (Exception e) {
            return DataResult.error(() -> "NBT illisible : " + s);
        }
    }, CompoundTag::toString);

    private ChronicleCodecs() {}

    public static Codec<Long> longRange(long min, long max) {
        return Codec.LONG.comapFlatMap(v -> v >= min && v <= max ? DataResult.success(v)
                : DataResult.error(() -> "valeur hors limites [" + min + ", " + max + "] : " + v), v -> v);
    }

    public static Codec<Double> coordinate() {
        return Codec.DOUBLE.comapFlatMap(v -> Double.isFinite(v) && Math.abs(v) <= 10_000 ? DataResult.success(v)
                : DataResult.error(() -> "position hors limites : " + v), v -> v);
    }

    public static <T> Codec<List<T>> list(Codec<T> element, int min, int max) {
        return element.listOf().flatXmap(l -> sized(l, min, max), l -> sized(l, min, max));
    }

    private static <T> DataResult<List<T>> sized(List<T> l, int min, int max) {
        return l.size() >= min && l.size() <= max ? DataResult.success(l)
                : DataResult.error(() -> "liste de " + l.size() + " éléments (attendu " + min + " à " + max + ")");
    }

    /** Champ facultatif avec défaut. */
    public static <T> MapCodec<T> def(Codec<T> codec, String name, T def) {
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

    /** Champ facultatif sans défaut. */
    public static <T> MapCodec<Optional<T>> opt(Codec<T> codec, String name) {
        return new MapCodec<>() {
            @Override
            public <O> Stream<O> keys(DynamicOps<O> ops) {
                return Stream.of(ops.createString(name));
            }

            @Override
            public <O> DataResult<Optional<T>> decode(DynamicOps<O> ops, MapLike<O> input) {
                O v = input.get(name);
                return v == null ? DataResult.success(Optional.empty()) : codec.parse(ops, v).map(Optional::of);
            }

            @Override
            public <O> RecordBuilder<O> encode(Optional<T> input, DynamicOps<O> ops, RecordBuilder<O> prefix) {
                return input.isPresent() ? prefix.add(name, codec.encodeStart(ops, input.get())) : prefix;
            }
        };
    }
}
