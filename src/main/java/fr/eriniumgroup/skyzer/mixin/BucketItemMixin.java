package fr.eriniumgroup.skyzer.mixin;

import fr.eriniumgroup.skyzer.actionlog.capture.BlockCapture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Journal des actions : poser ou ramasser un liquide au seau ne déclenche aucun événement de bloc. La surcharge à cinq
 * arguments de {@code emptyContents} est ajoutée par Forge, d'où {@code remap = false}.
 */
@Mixin(BucketItem.class)
public abstract class BucketItemMixin {

    /** Quand la case visée ne peut pas le recevoir, la méthode se rappelle sur la voisine : une seule ligne. */
    @Unique
    private boolean skyzer$voisine;

    @Inject(method = "emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;"
            + "Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/BucketItem;emptyContents("
                    + "Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/item/ItemStack;)Z",
                    shift = At.Shift.AFTER), remap = false)
    private void skyzer$apresVoisine(Player player, Level level, BlockPos pos, BlockHitResult hit, ItemStack container,
                                     CallbackInfoReturnable<Boolean> cir) {
        skyzer$voisine = true;
    }

    @Inject(method = "emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;"
            + "Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At("RETURN"), remap = false)
    private void skyzer$seauVide(Player player, Level level, BlockPos pos, BlockHitResult hit, ItemStack container,
                                 CallbackInfoReturnable<Boolean> cir) {
        boolean relayed = skyzer$voisine;
        skyzer$voisine = false;
        if (!relayed && player != null && cir.getReturnValueZ()) {
            BlockCapture.bucketEmptied(level, pos, ((BucketItem) (Object) this).getFluid(), player);
        }
    }

    /** {@code require = 0} : un autre mod qui redirige le même appel ne doit pas empêcher le jeu de démarrer. */
    @Redirect(method = "use", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/BucketPickup;"
            + "pickupBlock(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack skyzer$seauRempli(BucketPickup block, LevelAccessor level, BlockPos pos, BlockState state,
                                        Level world, Player player, InteractionHand hand) {
        ItemStack filled = block.pickupBlock(level, pos, state);
        BlockCapture.bucketFilled(level, pos, state, filled, player);
        return filled;
    }
}
