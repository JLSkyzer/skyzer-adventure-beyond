package fr.eriniumgroup.skyzer.fusion.port;

import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import fr.eriniumgroup.skyzer.fusion.FusionContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Port cinétique : un arbre Create le traverse selon son axe. */
public final class KineticPortBlock extends RotatedPillarKineticBlock implements IBE<KineticPortBlockEntity> {

    public KineticPortBlock(Properties properties) {
        super(properties);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(AXIS);
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == state.getValue(AXIS);
    }

    @Override
    public Class<KineticPortBlockEntity> getBlockEntityClass() {
        return KineticPortBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends KineticPortBlockEntity> getBlockEntityType() {
        return FusionContent.KINETIC_PORT_ENTITY.get();
    }
}
