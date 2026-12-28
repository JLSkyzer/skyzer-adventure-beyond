package fr.eriniumgroup.skyzer.warehouse.panel;

import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraftforge.fml.ModList;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseConfig;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Panneau de gestion (S7.1) : un pupitre à écran, relié aux données. On y regarde et on y règle, on n'y prend rien. */
public final class PanelBlock extends WarehouseBlock {

    private static final VoxelShape FOOT = box(2, 0, 2, 14, 2, 14), LEG = box(6, 2, 6, 10, 9, 10), DESK = box(0, 9, 0, 16, 16, 16);
    private static final VoxelShape SHAPE = Shapes.or(FOOT, LEG, DESK);

    public PanelBlock(Properties p) {
        super(p);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PanelBlockEntity(pos, state);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp && Guard.near(sp, level.dimension(), pos, 8.0) && WarehouseConfig.enabled()
                && level.getBlockEntity(pos) instanceof PanelBlockEntity be) {
            if (sp.isSecondaryUseActive() && hand == InteractionHand.MAIN_HAND && sp.getMainHandItem().isEmpty() && ModList.get().isLoaded("oc2r") && sp.getUUID().equals(be.owner())) {
                be.setComputers(!be.computers());
                sp.displayClientMessage(Texts.tr(be.computers() ? "warehouse.panel.computers.on" : "warehouse.panel.computers.off"), true);
            } else if (WarehouseAccess.may(sp, be, WarehouseRight.SEE)) {
                PanelHandlers.open(sp, be);
            } else {
                WarehouseAccess.refuse(sp, WarehouseRight.SEE);
            }
        }
        return InteractionResult.CONSUME;
    }
}
