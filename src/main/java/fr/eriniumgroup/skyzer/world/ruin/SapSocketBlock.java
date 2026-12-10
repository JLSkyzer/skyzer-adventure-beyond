package fr.eriniumgroup.skyzer.world.ruin;

import fr.eriniumgroup.skyzer.world.SkyzerMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Socle à Sève. {@code code=0} : un cristal de Sève ou un signal de redstone (front montant) l'active. {@code code=1..6} : seuls les trois leviers posés sur ses
 * côtés, tirés dans l'ordre, l'activent. Chargé, il ouvre les portes à portée et émet un signal pendant 200 ticks.
 */
public final class SapSocketBlock extends BaseEntityBlock {

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty CHARGED = BooleanProperty.create("charged");
    public static final BooleanProperty NATURAL = BooleanProperty.create("natural");
    public static final IntegerProperty CODE = IntegerProperty.create("code", 0, LeverSequence.MAX_CODE);
    static final int CHARGE_TICKS = 200;

    public SapSocketBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(CHARGED, false)
                .setValue(NATURAL, true).setValue(CODE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CHARGED, NATURAL, CODE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(NATURAL, false);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SapSocketBlockEntity(pos, state);
    }

    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return state.getValue(NATURAL) ? super.getDestroyProgress(state, player, level, pos)
                : player.getDigSpeed(state, pos) / 90.0F;
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return !state.getValue(NATURAL);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (state.getValue(CODE) != 0 || !held.is(SkyzerMaterials.SAP_CRYSTAL.get()) || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        // déjà actif : le cristal reste dans la main
        if (!state.getValue(CHARGED) && !level.isClientSide) {
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
            charge(level, pos, state);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        int code = state.getValue(CODE);
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof SapSocketBlockEntity be)) {
            return;
        }
        if (code == 0) {
            // front montant seulement : un fil alimenté par le socle lui-même ne le recharge pas en boucle
            if (be.risingEdge(level.hasNeighborSignal(pos)) && !state.getValue(CHARGED)) {
                charge(level, pos, state);
            }
            return;
        }
        Direction facing = state.getValue(FACING);
        Direction[] sides = {facing.getClockWise(), facing, facing.getCounterClockWise()};
        int mask = 0;
        for (int i = 0; i < sides.length; i++) {
            if (level.getSignal(pos.relative(sides[i]), sides[i]) > 0) {
                mask |= 1 << i;
            }
        }
        if (be.apply(code, mask) && !state.getValue(CHARGED)) {
            charge(level, pos, state);
        }
    }

    private void charge(Level level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state.setValue(CHARGED, true), Block.UPDATE_ALL);
        level.scheduleTick(pos, this, CHARGE_TICKS);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0F, 1.0F);
        SapDoorNetwork.openAround(level, pos);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(CHARGED)) {
            level.setBlock(pos, state.setValue(CHARGED, false), Block.UPDATE_ALL);
            SapDoorNetwork.scheduleClose(level, pos, SapDoorBlock.CLOSE_DELAY);
        }
    }

    @Override
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(CHARGED) ? 15 : 0;
    }
}
