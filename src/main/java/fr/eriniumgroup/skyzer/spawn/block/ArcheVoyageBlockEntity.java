package fr.eriniumgroup.skyzer.spawn.block;

import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.spawn.SpawnBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Entité de l'Arche de voyage : aucun état propre (le propriétaire est nul : bloc du serveur, staff seulement). */
public final class ArcheVoyageBlockEntity extends OwnedBlockEntity {
    public ArcheVoyageBlockEntity(BlockPos pos, BlockState state) {
        super(SpawnBlocks.ARCHE_BE.get(), pos, state);
    }
}
