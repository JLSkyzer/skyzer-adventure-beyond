package fr.eriniumgroup.skyzer.messenger.terminal;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Terminal d'expédition : exige un propriétaire (il n'existe pas de terminal d'expédition public). */
public final class ShippingTerminalBlock extends AbstractTerminalBlock {

    public static Block create() {
        return new ShippingTerminalBlock(BlockBehaviour.Properties.of().noOcclusion().lightLevel(s -> 6));
    }

    private ShippingTerminalBlock(BlockBehaviour.Properties p) {
        super(p);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ShippingTerminalBlockEntity(pos, state);
    }
}
