package fr.eriniumgroup.skyzer.warehouse.rail;

import fr.eriniumgroup.skyzer.warehouse.WarehouseSounds;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlock;
import fr.eriniumgroup.skyzer.warehouse.net.CableBlock;
import fr.eriniumgroup.skyzer.warehouse.net.Closures;
import fr.eriniumgroup.skyzer.warehouse.net.DataNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Rail des robots. Il se raccorde seul à ses voisins : droit, angle, T, croix. Un câble de données peut passer dessous,
 * dans le même bloc.
 */
public final class RailBlock extends Block implements DataNode, RailPiece {

    public static final BooleanProperty CABLE = BooleanProperty.create("cable");
    /** Raccords des rails. */
    public static final Map<Direction, BooleanProperty> RAIL = Map.of(Direction.NORTH, BlockStateProperties.NORTH, Direction.EAST,
            BlockStateProperties.EAST, Direction.SOUTH, BlockStateProperties.SOUTH, Direction.WEST, BlockStateProperties.WEST);
    /** Raccords du câble qui passe dessous. */
    public static final Map<Direction, BooleanProperty> WIRE = new EnumMap<>(Direction.class);
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 3, 16);

    static {
        Direction.Plane.HORIZONTAL.forEach(d -> WIRE.put(d, BooleanProperty.create("cable_" + d.getName())));
    }

    public RailBlock(Properties p) {
        super(p);
        BlockState s = stateDefinition.any().setValue(CABLE, false);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            s = s.setValue(RAIL.get(d), false).setValue(WIRE.get(d), false);
        }
        registerDefaultState(s);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(CABLE);
        RAIL.values().forEach(b::add);
        WIRE.values().forEach(b::add);
    }

    @Override
    public RailMap.Shape shape(BlockState state) {
        return RailMap.Shape.FLAT;
    }

    @Override
    public boolean carriesData(BlockState state) {
        return state.getValue(CABLE);
    }

    /** Un robot passe-t-il de ce rail au bloc voisin ? Un Garage ne s'ouvre que par sa porte. */
    private static boolean railTo(BlockGetter level, BlockPos pos, Direction d) {
        if (Closures.closed(level, pos, d)) {
            return false;
        }
        BlockState s = level.getBlockState(pos.relative(d));
        return s.getBlock() instanceof GarageBlock ? s.getValue(GarageBlock.FACING) == d.getOpposite() : RailPiece.leads(level, pos, RailMap.Shape.FLAT, d);
    }

    private static BlockState join(BlockState s, BlockGetter level, BlockPos pos, Direction d) {
        return s.setValue(RAIL.get(d), railTo(level, pos, d)).setValue(WIRE.get(d), s.getValue(CABLE) && CableBlock.joins(level, pos, d));
    }

    /** Une pente a changé juste sous le bord de ce rail. */
    static void rejoin(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof RailBlock) {
            level.setBlock(pos, joinAll(s, level, pos), Block.UPDATE_ALL);
        }
    }

    private static BlockState joinAll(BlockState s, BlockGetter level, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            s = join(s, level, pos, d);
        }
        return s;
    }

    /** Posé sur un câble, le rail le garde sous lui. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState there = ctx.getLevel().getBlockState(ctx.getClickedPos());
        return joinAll(defaultBlockState().setValue(CABLE, there.getBlock() instanceof CableBlock), ctx.getLevel(), ctx.getClickedPos());
    }

    @Override
    public BlockState updateShape(BlockState state, Direction d, BlockState n, LevelAccessor level, BlockPos pos, BlockPos at) {
        if (!state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return d.getAxis().isVertical() ? state : join(state, level, pos, d);
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return canSupportRigidBlock(level, pos.below());
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (state.getValue(CABLE) || !held.is(WarehouseContent.CABLE_ITEM.get()) || !player.mayBuild()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            level.setBlock(pos, joinAll(state.setValue(CABLE, true), level, pos), Block.UPDATE_ALL);
            level.playSound(null, pos, WarehouseSounds.LINK.get(), SoundSource.BLOCKS, 1F, 1F);
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> out = new ArrayList<>(super.getDrops(state, params));
        if (state.getValue(CABLE)) {
            out.add(new ItemStack(WarehouseContent.CABLE_ITEM.get()));
        }
        return out;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!old.is(this) || old.getValue(CABLE) != state.getValue(CABLE)) {
            WarehouseService.changed(level, pos);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        super.onRemove(state, level, pos, now, moving);
        if (!now.is(this)) {
            WarehouseService.changed(level, pos);
        }
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }
}
