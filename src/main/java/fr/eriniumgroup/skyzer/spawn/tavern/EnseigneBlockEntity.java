package fr.eriniumgroup.skyzer.spawn.tavern;

import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.spawn.SpawnBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Entité de l'enseigne : portée du rendu du texte. */
public final class EnseigneBlockEntity extends OwnedBlockEntity {
    public EnseigneBlockEntity(BlockPos pos, BlockState state) {
        super(SpawnBlocks.ENSEIGNE_BE.get(), pos, state);
    }
}
