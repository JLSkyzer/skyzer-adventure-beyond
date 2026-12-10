package fr.eriniumgroup.skyzer.world.guardian.arena;

import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.protection.ProtectedBlock;
import fr.eriniumgroup.skyzer.world.guardian.GuardianContent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jetbrains.annotations.Nullable;

/** Cœur d'arène : réveille le Gardien de sa famille. Incassable, posé et démonté par le staff seulement. */
public final class ArenaCoreBlock extends ProtectedBlock {

    public static final EnumProperty<ArenaFamily> FAMILY = EnumProperty.create("family", ArenaFamily.class);

    public ArenaCoreBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FAMILY, ArenaFamily.SEVE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FAMILY);
    }

    @Override
    protected boolean staffOnly() {
        return true;
    }

    @Override
    protected ItemStack dismantleDrop(ServerLevel l, BlockPos pos, BlockState s, OwnedBlockEntity be) {
        ItemStack stack = new ItemStack(this);
        stack.getOrCreateTagElement("BlockStateTag").putString("family", s.getValue(FAMILY).getSerializedName());
        return stack;
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && level instanceof ServerLevel server) {
            if (server.getBlockEntity(pos) instanceof ArenaCoreBlockEntity core) {
                core.abort();
            }
            ArenaRegistry.get(server.getServer()).remove(server.dimension(), pos);
        }
        super.onRemove(state, level, pos, next, moving);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ArenaCoreBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, GuardianContent.ARENA_CORE_ENTITY.get(), ArenaCoreBlockEntity::serverTick);
    }
}
