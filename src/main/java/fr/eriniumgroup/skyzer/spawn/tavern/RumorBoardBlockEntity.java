package fr.eriniumgroup.skyzer.spawn.tavern;

import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.spawn.SpawnBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Entité du Tableau des rumeurs : aucun état propre. */
public final class RumorBoardBlockEntity extends OwnedBlockEntity {
    public RumorBoardBlockEntity(BlockPos pos, BlockState state) {
        super(SpawnBlocks.RUMEURS_BE.get(), pos, state);
    }
}
