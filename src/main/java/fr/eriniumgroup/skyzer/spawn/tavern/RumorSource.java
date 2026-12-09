package fr.eriniumgroup.skyzer.spawn.tavern;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;

import java.util.List;

/** Source de rumeurs du Tableau : ruines, Gardiens, événements, lore. */
public interface RumorSource {

    String id();

    List<Rumor> rumors(ServerLevel spawnLevel, BlockPos boardPos, RandomSource random);
}
