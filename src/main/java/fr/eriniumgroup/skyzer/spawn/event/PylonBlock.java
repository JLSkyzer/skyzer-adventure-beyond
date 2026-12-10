package fr.eriniumgroup.skyzer.spawn.event;

import fr.eriniumgroup.skyzer.protection.ProtectedBlock;
import fr.eriniumgroup.skyzer.spawn.SpawnBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Cœur du Pylône : lumière et particules selon l'état global des événements ; un clic liste les événements. */
public final class PylonBlock extends ProtectedBlock {

    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 16, 13);

    public enum Mood implements StringRepresentable {
        CALM("calm"), IMMINENT("imminent"), RUNNING("running");

        private final String name;

        Mood(String name) { this.name = name; }

        @Override
        public String getSerializedName() { return name; }

        public static Mood of(WorldEventStatus.State s) { return values()[s.ordinal()]; }
    }

    public static final EnumProperty<Mood> MOOD = EnumProperty.create("mood", Mood.class);

    public static Block create() {
        return new PylonBlock(BlockBehaviour.Properties.of().noOcclusion().lightLevel(s -> s.getValue(MOOD) == Mood.CALM ? 10 : 15));
    }

    private PylonBlock(BlockBehaviour.Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(MOOD, Mood.CALM));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(MOOD);
    }

    @Override
    protected boolean staffOnly() {
        return true;
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PylonBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != SpawnBlocks.PYLONE_BE.get()) {
            return null;
        }
        return (l, p, s, be) -> PylonBlockEntity.serverTick(l, p, s, (PylonBlockEntity) be);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            PylonInfo.send(sp);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
