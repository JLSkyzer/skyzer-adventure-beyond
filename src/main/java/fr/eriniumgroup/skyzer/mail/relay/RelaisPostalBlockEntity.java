package fr.eriniumgroup.skyzer.mail.relay;

import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Ne garde que le propriétaire (démontage) : le courrier est dans la {@code SavedData}, jamais dans le bloc. */
public final class RelaisPostalBlockEntity extends OwnedBlockEntity {

    public RelaisPostalBlockEntity(BlockPos pos, BlockState state) {
        super(PostalContent.RELAIS_POSTAL_BE.get(), pos, state);
    }
}
