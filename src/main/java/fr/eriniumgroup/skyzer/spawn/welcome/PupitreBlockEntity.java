package fr.eriniumgroup.skyzer.spawn.welcome;

import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.spawn.SpawnBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Entité du Pupitre d'accueil : aucun état propre. */
public final class PupitreBlockEntity extends OwnedBlockEntity {
    public PupitreBlockEntity(BlockPos pos, BlockState state) {
        super(SpawnBlocks.PUPITRE_BE.get(), pos, state);
    }
}
