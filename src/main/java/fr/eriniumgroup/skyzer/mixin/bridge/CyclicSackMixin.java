package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cyclic : le sac à coffre emporte un coffre plein ; jamais celui d'un autre. */
@Pseudo
@Mixin(targets = "com.lothrazar.cyclic.item.transporter.TileTransporterEmptyItem", remap = false)
public abstract class CyclicSackMixin {

    @Inject(method = "gatherTileEntity", at = @At("HEAD"), cancellable = true, remap = false)
    private static void skyzer$ownChest(BlockPos pos, Player player, Level level, BlockEntity be, CallbackInfo ci) {
        if (!TerrainGuard.check(level, pos, player, DomainAction.BUILD)) {
            ci.cancel();
        }
    }
}
