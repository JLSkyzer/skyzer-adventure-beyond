package fr.eriniumgroup.skyzer.mixin.bridge;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.contraptions.Contraption;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Create : assembler n'arrache rien au voisin ; démonter chez lui rend les blocs en objets. */
@Mixin(value = Contraption.class, remap = false)
public abstract class CreateContraptionMixin {

    @Shadow(remap = false)
    public BlockPos anchor;

    @Inject(method = "movementAllowed", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$leaveOthersBlocks(BlockState state, Level level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!ModBridge.contraption((Contraption) (Object) this, level, pos, DomainAction.BUILD)) {
            cir.setReturnValue(false);
        }
    }

    @WrapOperation(method = "addBlocksToWorld", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/contraptions/Contraption;customBlockPlacement(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z", remap = false), remap = false)
    private boolean skyzer$dropAbroad(Contraption self, LevelAccessor level, BlockPos pos, BlockState state, Operation<Boolean> original, @Local StructureTemplate.StructureBlockInfo info) {
        if (level instanceof ServerLevel server && !ModBridge.contraption(self, server, pos, DomainAction.BUILD)) {
            ModBridge.dropContraptionBlock(self, server, pos, state, info);
            return true;
        }
        return original.call(self, level, pos, state);
    }
}
