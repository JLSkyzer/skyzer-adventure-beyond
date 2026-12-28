package fr.eriniumgroup.skyzer.spawn.tavern;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;

import java.util.List;

/** Source de rumeurs du Tableau : ruines, Gardiens, événements, lore. */
public interface RumorSource {

    String id();

    /** Vrai si {@link #rumors} peut répondre sans attendre ; sinon la source se prépare, et on redemande plus tard. */
    default boolean ready(ServerLevel spawnLevel, BlockPos boardPos) {
        return true;
    }

    List<Rumor> rumors(ServerLevel spawnLevel, BlockPos boardPos, RandomSource random);
}
