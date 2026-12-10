package fr.eriniumgroup.skyzer.contracts.block;

import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Entité commune aux deux blocs des Contrats : aucun état propre. */
public final class ContractBlockEntity extends OwnedBlockEntity {

    public ContractBlockEntity(BlockPos pos, BlockState state) {
        super(ContractsContent.BLOCK_ENTITY.get(), pos, state);
    }
}
