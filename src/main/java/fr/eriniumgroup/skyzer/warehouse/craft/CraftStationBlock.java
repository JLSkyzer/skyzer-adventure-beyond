package fr.eriniumgroup.skyzer.warehouse.craft;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Station de craft : un établi où l'on voit la pièce se faire. */
public final class CraftStationBlock extends WorkBlock {

    private static final VoxelShape SHAPE = Shapes.or(box(1, 0, 1, 15, 11, 15), box(0, 11, 0, 16, 13, 16));

    public CraftStationBlock(Properties p) {
        super(p);
    }

    @Override
    protected void open(ServerPlayer p, WorkBlockEntity be) {
        CraftHandlers.openStation(p, (CraftStationBlockEntity) be);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CraftStationBlockEntity(pos, state);
    }
}
