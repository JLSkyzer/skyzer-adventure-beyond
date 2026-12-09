package fr.eriniumgroup.skyzer.economy.borne;

import fr.eriniumgroup.skyzer.economy.EconomyContent;
import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Entité de la Borne : un propriétaire, rien d'autre (la case de dépôt est toujours vide). */
public final class BorneBlockEntity extends OwnedBlockEntity {
    public BorneBlockEntity(BlockPos pos, BlockState state) {
        super(EconomyContent.BORNE_BE.get(), pos, state);
    }
}
