package fr.eriniumgroup.skyzer.mixin.bridge;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.foundation.utility.AbstractBlockBreakQueue;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.MachineScope;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Create : la scie abat un arbre entier ; ses blocs chez le voisin restent debout. */
@Mixin(value = AbstractBlockBreakQueue.class, remap = false)
public abstract class CreateTreeMixin {

    @ModifyReturnValue(method = "makeCallbackFor", at = @At("RETURN"), remap = false)
    private Consumer<BlockPos> skyzer$ownTrunkOnly(Consumer<BlockPos> original, @Local(argsOnly = true) Level level, @Local(argsOnly = true) Player player) {
        return pos -> {
            if (player != null ? TerrainGuard.allows(level, pos, Actor.of(player), DomainAction.BUILD) : MachineScope.allows(level, pos, DomainAction.BUILD, "create")) {
                original.accept(pos);
            }
        };
    }
}
