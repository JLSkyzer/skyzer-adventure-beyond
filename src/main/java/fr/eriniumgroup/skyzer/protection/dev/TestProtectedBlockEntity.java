package fr.eriniumgroup.skyzer.protection.dev;

import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.protection.ProtectionContent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Entité du bloc d'essai (développement seulement). */
public final class TestProtectedBlockEntity extends OwnedBlockEntity {
    public TestProtectedBlockEntity(BlockPos pos, BlockState state) {
        super(ProtectionContent.TEST_PROTECTED_BE.get(), pos, state);
    }
}
