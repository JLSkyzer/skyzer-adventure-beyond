package fr.eriniumgroup.skyzer.messenger.auto;

import fr.eriniumgroup.skyzer.messenger.MessengerConfig;
import fr.eriniumgroup.skyzer.messenger.terminal.AbstractTerminalBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiFunction;

/** Bloc des deux terminaux automatiques : mêmes protections que les manuels, plus la redstone et le pas de logique. */
public final class AutoTerminalBlock extends AbstractTerminalBlock {

    private final BiFunction<BlockPos, BlockState, AbstractAutoTerminalBlockEntity> factory;

    private AutoTerminalBlock(BlockBehaviour.Properties p,
                              BiFunction<BlockPos, BlockState, AbstractAutoTerminalBlockEntity> factory) {
        super(p);
        this.factory = factory;
    }

    public static Block create(BiFunction<BlockPos, BlockState, AbstractAutoTerminalBlockEntity> factory) {
        return new AutoTerminalBlock(BlockBehaviour.Properties.of().noOcclusion().lightLevel(s -> 6), factory);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return factory.apply(pos, state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, BlockPos fromPos, boolean moving) {
        super.neighborChanged(state, level, pos, from, fromPos, moving);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof AbstractAutoTerminalBlockEntity be) {
            be.onNeighborSignal(level.hasNeighborSignal(pos));
        }
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return (l, pos, s, be) -> {
            if (be instanceof AbstractAutoTerminalBlockEntity t
                    && Math.floorMod(l.getGameTime() + pos.hashCode(), (long) MessengerConfig.autoStepTicks()) == 0) {
                t.step();
            }
        };
    }
}
