package fr.eriniumgroup.skyzer.warehouse.garage;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Garage : le robot y vit, l'énergie y entre. Sa porte (face avant) donne sur un rail. */
public final class GarageBlock extends WarehouseBlock {

    public static final EnumProperty<Beacon> BEACON = EnumProperty.create("beacon", Beacon.class);
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        VoxelShape roof = Shapes.or(box(0, 0, 0, 16, 1, 16), box(0, 15, 0, 16, 16, 16));
        VoxelShape n = box(0, 0, 0, 16, 16, 1), s = box(0, 0, 15, 16, 16, 16), w = box(0, 0, 0, 1, 16, 16), e = box(15, 0, 0, 16, 16, 16);
        SHAPES.put(Direction.NORTH, Shapes.or(roof, s, w, e));
        SHAPES.put(Direction.SOUTH, Shapes.or(roof, n, w, e));
        SHAPES.put(Direction.WEST, Shapes.or(roof, n, s, e));
        SHAPES.put(Direction.EAST, Shapes.or(roof, n, s, w));
    }

    public GarageBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(BEACON, Beacon.OFF));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(BEACON);
    }

    /** Le gyrophare change : même Garage, au même endroit, le réseau n'a rien à relire. */
    private boolean light(BlockState a, BlockState b) {
        return a.is(this) && b.is(this) && a.getValue(FACING) == b.getValue(FACING);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!light(state, old)) {
            super.onPlace(state, level, pos, old, moving);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        if (!light(state, now)) {
            super.onRemove(state, level, pos, now, moving);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GarageBlockEntity(pos, state);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPES.get(s.getValue(FACING));
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.getItemInHand(hand).isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof GarageBlockEntity be) {
            if (WarehouseAccess.may(sp, be, WarehouseRight.SEE)) {
                sp.displayClientMessage(WarehouseService.get(sp.server).describe(be), true);
            } else {
                WarehouseAccess.refuse(sp, WarehouseRight.SEE);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** La charge du robot part avec le Garage : elle sera rangée une fois le Garage reposé. */
    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof GarageBlockEntity be ? be.asItem() : new ItemStack(this));
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && level.getBlockEntity(pos) instanceof GarageBlockEntity be) {
            ItemStack s = be.asItem();
            if (s.hasTag()) {
                popResource(level, pos, s);
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }
}
