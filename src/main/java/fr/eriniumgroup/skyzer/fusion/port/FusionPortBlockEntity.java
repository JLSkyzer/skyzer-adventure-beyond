package fr.eriniumgroup.skyzer.fusion.port;

import fr.eriniumgroup.skyzer.fusion.FusionCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** Port de mana, d'énergie ou d'objets. */
public abstract class FusionPortBlockEntity extends BlockEntity implements FusionPort {

    @Nullable
    private BlockPos core;

    protected FusionPortBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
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
