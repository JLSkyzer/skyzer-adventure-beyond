package fr.eriniumgroup.skyzer.world.fauna;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.world.WorldFlags;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.common.world.ModifiableBiomeInfo;

/**
 * {@code skyzer_beyond:fauna_spawns} : comme {@code forge:add_spawns}, mais seulement quand la faune est activée.
 * Coupée, la liste d'apparition des biomes reste intacte : un prédicat qui refuse consommerait quand même des tentatives
 * et raréfierait les créatures des autres mods. Le changement d'interrupteur demande un redémarrage.
 */
public record GatedSpawnModifier(HolderSet<Biome> biomes, MobSpawnSettings.SpawnerData spawner) implements BiomeModifier {

    static final Codec<GatedSpawnModifier> CODEC = RecordCodecBuilder.create(i -> i.group(
            Biome.LIST_CODEC.fieldOf("biomes").forGetter(GatedSpawnModifier::biomes),
            MobSpawnSettings.SpawnerData.CODEC.fieldOf("spawner").forGetter(GatedSpawnModifier::spawner)
    ).apply(i, GatedSpawnModifier::new));

    @Override
    public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (phase == Phase.ADD && WorldFlags.enabled(WorldFlags.FAUNA) && biomes.contains(biome)) {
            builder.getMobSpawnSettings().addSpawn(spawner.type.getCategory(), spawner);
        }
    }

    @Override
    public Codec<? extends BiomeModifier> codec() {
        return FaunaContent.SPAWNS_CODEC.get();
    }
}
