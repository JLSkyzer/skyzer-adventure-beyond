package fr.eriniumgroup.skyzer.space.city.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.space.city.layout.CityLayout;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

import java.util.stream.Stream;

/** Biomes en anneaux autour du Palais (le découpage est celui de {@link CityLayout}). */
public class RadialCityBiomeSource extends BiomeSource {

    public static final Codec<RadialCityBiomeSource> CODEC = RecordCodecBuilder.create(i -> i.group(
            Biome.CODEC.fieldOf("city_heart").forGetter(s -> s.heart),
            Biome.CODEC.fieldOf("collapsed_quarters").forGetter(s -> s.collapsed),
            Biome.CODEC.fieldOf("frozen_gardens").forGetter(s -> s.gardens),
            Biome.CODEC.fieldOf("frost_isles").forGetter(s -> s.isles)
    ).apply(i, RadialCityBiomeSource::new));

    /** Répartition fixe des jardins dans les quartiers : indépendante de la graine, le plan de la Cité aussi. */
    private static final SimplexNoise GARDENS = new SimplexNoise(RandomSource.create(0x5ce7e1L));

    private final Holder<Biome> heart;
    private final Holder<Biome> collapsed;
    private final Holder<Biome> gardens;
    private final Holder<Biome> isles;

    public RadialCityBiomeSource(Holder<Biome> heart, Holder<Biome> collapsed, Holder<Biome> gardens,
                                 Holder<Biome> isles) {
        this.heart = heart;
        this.collapsed = collapsed;
        this.gardens = gardens;
        this.isles = isles;
    }

    @Override
    protected Codec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.of(heart, collapsed, gardens, isles);
    }

    @Override
    public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
        int x = quartX << 2;
        int z = quartZ << 2;
        return switch (CityLayout.biomeAt(x, z, GARDENS.getValue(x / 256.0, z / 256.0))) {
            case CITY_HEART -> heart;
            case COLLAPSED_QUARTERS -> collapsed;
            case FROZEN_GARDENS -> gardens;
            case FROST_ISLES -> isles;
        };
    }
}
