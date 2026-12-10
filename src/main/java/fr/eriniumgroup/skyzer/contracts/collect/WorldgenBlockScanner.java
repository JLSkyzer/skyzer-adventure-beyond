package fr.eriniumgroup.skyzer.contracts.collect;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Blocs que la génération d'une dimension peut poser (filons, végétation, terrain) : on réécrit en JSON les
 * éléments de génération et on relève les noms de blocs.
 */
public final class WorldgenBlockScanner {

    private final RegistryOps<JsonElement> ops;
    private final Map<ConfiguredFeature<?, ?>, Set<String>> cache = new IdentityHashMap<>();
    private final Map<NoiseGeneratorSettings, Set<String>> noiseCache = new HashMap<>();
    private int failures;

    WorldgenBlockScanner(ServerLevel any) {
        this.ops = RegistryOps.create(JsonOps.INSTANCE, any.getServer().registryAccess());
    }

    int failures() {
        return failures;
    }

    Set<String> scan(ServerLevel level) {
        Set<String> out = new LinkedHashSet<>();
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        for (Holder<Biome> biome : generator.getBiomeSource().possibleBiomes()) {
            for (HolderSet<PlacedFeature> step : biome.value().getGenerationSettings().features()) {
                for (Holder<PlacedFeature> placed : step) {
                    try {
                        placed.value().getFeatures().forEach(f -> out.addAll(cache.computeIfAbsent(f, this::feature)));
                    } catch (RuntimeException | LinkageError e) {
                        failures++;
                    }
                }
            }
        }
        if (generator instanceof NoiseBasedChunkGenerator noise) {
            out.addAll(noiseCache.computeIfAbsent(noise.generatorSettings().value(), this::noise));
        }
        return out;
    }

    private Set<String> feature(ConfiguredFeature<?, ?> feature) {
        Set<String> names = new LinkedHashSet<>();
        try {
            var encoded = ConfiguredFeature.DIRECT_CODEC.encodeStart(ops, feature).result();
            if (encoded.isPresent()) {
                names(encoded.get(), names, 0);
            } else {
                failures++;
            }
        } catch (RuntimeException | LinkageError e) {
            failures++;
        }
        return names;
    }

    private Set<String> noise(NoiseGeneratorSettings settings) {
        Set<String> names = new LinkedHashSet<>();
        try {
            var encoded = NoiseGeneratorSettings.DIRECT_CODEC.encodeStart(ops, settings).result();
            if (encoded.isPresent()) {
                names(encoded.get(), names, 0);
            } else {
                failures++;
            }
        } catch (RuntimeException | LinkageError e) {
            failures++;
        }
        return names;
    }

    private static void names(JsonElement e, Set<String> out, int depth) {
        if (depth > 64) {
            return;
        }
        if (e.isJsonArray()) {
            e.getAsJsonArray().forEach(c -> names(c, out, depth + 1));
        } else if (e.isJsonObject()) {
            for (var entry : e.getAsJsonObject().entrySet()) {
                JsonElement v = entry.getValue();
                if (entry.getKey().equals("Name") && v.isJsonPrimitive()) {
                    ResourceLocation id = ResourceLocation.tryParse(v.getAsString());
                    if (id != null && BuiltInRegistries.BLOCK.containsKey(id)) {
                        out.add(id.toString());
                    }
                } else {
                    names(v, out, depth + 1);
                }
            }
        }
    }
}
