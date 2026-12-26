package fr.eriniumgroup.skyzer.domain.beacon;

import fr.eriniumgroup.skyzer.domain.DomainContent;
import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Retient seulement son poseur : le Domaine lui-même vit dans {@code DomainService}. */
public final class DomainBeaconBlockEntity extends OwnedBlockEntity {

    /** Choix fait Balise en main, le temps de la pose. */
    public transient boolean forCrew;

    public DomainBeaconBlockEntity(BlockPos pos, BlockState state) {
        super(DomainContent.BEACON_BE.get(), pos, state);
    }
}
