package fr.eriniumgroup.skyzer.fusion.port;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import fr.eriniumgroup.skyzer.fusion.FusionContent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Lit la vitesse de l'arbre ; sa contrainte est déclarée à {@code BlockStressValues}. */
public final class KineticPortBlockEntity extends KineticBlockEntity {

    public KineticPortBlockEntity(BlockPos pos, BlockState state) {
        super(FusionContent.KINETIC_PORT_ENTITY.get(), pos, state);
    }
}
