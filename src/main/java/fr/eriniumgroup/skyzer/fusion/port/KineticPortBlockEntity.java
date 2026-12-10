package fr.eriniumgroup.skyzer.fusion.port;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import fr.eriniumgroup.skyzer.fusion.FusionContent;
import fr.eriniumgroup.skyzer.fusion.FusionCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** Lit la vitesse de l'arbre ; sa contrainte est déclarée à {@code BlockStressValues}. */
public final class KineticPortBlockEntity extends KineticBlockEntity implements FusionPort {

    @Nullable
    private BlockPos core;

    public KineticPortBlockEntity(BlockPos pos, BlockState state) {
        super(FusionContent.KINETIC_PORT_ENTITY.get(), pos, state);
    }

    @Override
    public void setCore(@Nullable BlockPos core) {
        this.core = core;
    }

    @Override
    @Nullable
    public FusionCoreBlockEntity core() {
        return FusionPort.holder(level, core, worldPosition);
    }
}
