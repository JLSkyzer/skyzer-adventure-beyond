package fr.eriniumgroup.skyzer.messenger.terminal;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Terminal de commande ({@code terminal_commande}, id imposé par les repères du spawn). */
public final class OrderTerminalBlock extends AbstractTerminalBlock {

    public static Block create() {
        return new OrderTerminalBlock(BlockBehaviour.Properties.of().noOcclusion().lightLevel(s -> 6));
    }

    private OrderTerminalBlock(BlockBehaviour.Properties p) {
        super(p);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OrderTerminalBlockEntity(pos, state);
    }
}
