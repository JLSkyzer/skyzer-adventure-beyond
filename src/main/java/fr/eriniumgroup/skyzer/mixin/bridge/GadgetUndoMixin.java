package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Building Gadgets : « annuler » remet des blocs sans rien demander, même sur un terrain pris depuis. */
@Pseudo
@Mixin(targets = "com.direwolf20.buildinggadgets2.common.events.ServerTickHandler", remap = false)
public abstract class GadgetUndoMixin {

    /** Position absolue convenue par le mod quand rien n'est visé. */
    private static final BlockPos ABSOLUTE = new BlockPos(-999, -999, -999);

    @Inject(method = "addToMap", at = @At("HEAD"), cancellable = true, remap = false)
    private static void skyzer$ownGround(UUID build, @Coerce Object block, Level level, byte render, Player player, boolean needed, boolean returned, ItemStack gadget, @Coerce Object kind, boolean drops, BlockPos origin, CallbackInfo ci) {
        // « couper » vérifie chaque bloc lui-même au moment d'agir, et a besoin de sa liste entière
        if ("CUT".equals(String.valueOf(kind)) || !(ModBridge.field(block, "pos") instanceof BlockPos pos)) {
            return;
        }
        if (!TerrainGuard.check(level, origin.equals(ABSOLUTE) ? pos : pos.offset(origin), player, DomainAction.BUILD)) {
            ci.cancel();
        }
    }
}
