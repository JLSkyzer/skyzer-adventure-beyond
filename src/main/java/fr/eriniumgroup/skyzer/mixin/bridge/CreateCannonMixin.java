package fr.eriniumgroup.skyzer.mixin.bridge;

import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Create : le canon à schémas ne bâtit pas chez le voisin. */
@Mixin(value = SchematicannonBlockEntity.class, remap = false)
public abstract class CreateCannonMixin {

    @Inject(method = "shouldPlace", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$stayHome(BlockPos pos, BlockState state, BlockEntity be, BlockState toReplace, BlockState toReplaceOther, boolean isNormalCube, CallbackInfoReturnable<Boolean> cir) {
        if (!skyzer$may(pos)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "launchEntity", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$noEntity(BlockPos target, ItemStack stack, Entity entity, CallbackInfo ci) {
        if (!skyzer$may(target)) {
            ci.cancel();
        }
    }

    private boolean skyzer$may(BlockPos target) {
        BlockEntity self = (BlockEntity) (Object) this;
        return TerrainGuard.machine(self.getLevel(), self.getBlockPos(), target, DomainAction.BUILD, "create");
    }
}
