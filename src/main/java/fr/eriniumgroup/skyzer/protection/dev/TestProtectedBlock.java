package fr.eriniumgroup.skyzer.protection.dev;

import fr.eriniumgroup.skyzer.protection.ProtectedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Bloc protégé d'essai, enregistré seulement hors production (écart E11). */
public final class TestProtectedBlock extends ProtectedBlock {

    public static Block create() {
        return new TestProtectedBlock(BlockBehaviour.Properties.copy(net.minecraft.world.level.block.Blocks.BEDROCK));
    }

    private TestProtectedBlock(BlockBehaviour.Properties p) {
        super(p);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TestProtectedBlockEntity(pos, state);
    }
}
