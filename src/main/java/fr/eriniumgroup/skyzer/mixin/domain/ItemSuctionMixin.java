package fr.eriniumgroup.skyzer.mixin.domain;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fr.eriniumgroup.skyzer.protection.guard.MachineScope;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Domaines : une machine ne voit pas les objets au sol chez le voisin. Aimants, collecteurs et fleurs de tous les mods
 * cherchent leurs proies par cette porte ; elle ne s'ouvre qu'autour d'un bloc en train d'agir.
 */
@Mixin(Level.class)
public abstract class ItemSuctionMixin {

    @Inject(method = "getEntities(Lnet/minecraft/world/level/entity/EntityTypeTest;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;Ljava/util/List;I)V", at = @At("RETURN"))
    private void skyzer$leaveOthersLoot(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) List<? super Entity> found) {
        skyzer$filter(found);
    }

    @ModifyReturnValue(method = "getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;", at = @At("RETURN"))
    private List<Entity> skyzer$leaveOthersLoot(List<Entity> found) {
        skyzer$filter(found);
        return found;
    }

    private void skyzer$filter(List<?> found) {
        BlockEntity machine = found.isEmpty() ? null : MachineScope.ticking((Level) (Object) this);
        if (machine != null) {
            found.removeIf(e -> (e instanceof ItemEntity || e instanceof ExperienceOrb)
                    && TerrainGuard.crosses((Level) (Object) this, machine.getBlockPos(), ((Entity) e).blockPosition()));
        }
    }
}
