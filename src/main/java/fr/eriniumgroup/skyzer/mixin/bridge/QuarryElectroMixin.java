package fr.eriniumgroup.skyzer.mixin.bridge;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Electrodynamics : la carrière s'arrête à la frontière. */
@Pseudo
@Mixin(targets = "electrodynamics.common.tile.machines.quarry.TileQuarry", remap = false)
public abstract class QuarryElectroMixin {

    @Inject(method = "mineBlock", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$ownRock(BlockPos pos, BlockState state, float strength, Level level, ItemStack head, @Coerce Object inventory, Player player, CallbackInfoReturnable<Boolean> cir) {
        if (!skyzer$may(level, pos)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "lambda$cleanRing$1", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$ownRing(Level level, BlockPos pos, CallbackInfo ci) {
        if (!skyzer$may(level, pos)) {
            ci.cancel();
        }
    }

    @WrapOperation(method = "clearArea", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;m_46953_(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;)Z", remap = false), remap = false)
    private boolean skyzer$ownArea(Level level, BlockPos pos, boolean drop, Entity breaker, Operation<Boolean> original) {
        return skyzer$may(level, pos) && original.call(level, pos, drop, breaker);
    }

    @WrapOperation(method = {"strip", "stripWithCorners"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;m_46597_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z", remap = false), remap = false)
    private boolean skyzer$ownFrame(Level level, BlockPos pos, BlockState frame, Operation<Boolean> original) {
        return skyzer$may(level, pos) && original.call(level, pos, frame);
    }

    private boolean skyzer$may(Level level, BlockPos pos) {
        return TerrainGuard.machine(level, ((BlockEntity) (Object) this).getBlockPos(), pos, DomainAction.BUILD, "electrodynamics");
    }
}
