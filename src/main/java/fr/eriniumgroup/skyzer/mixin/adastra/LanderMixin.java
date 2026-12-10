package fr.eriniumgroup.skyzer.mixin.adastra;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import earth.terrarium.adastra.common.entities.vehicles.Lander;
import fr.eriniumgroup.skyzer.space.Space;
import fr.eriniumgroup.skyzer.space.equipment.ModuleKind;
import fr.eriniumgroup.skyzer.space.equipment.SpaceEquipment;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Avec un parachute, on peut quitter l'atterrisseur en plein vol. */
@Mixin(value = Lander.class, remap = false)   // méthode propre à Ad Astra, sans correspondance Minecraft
public abstract class LanderMixin {

    @ModifyReturnValue(method = "isSafeToDismount", at = @At("RETURN"))
    private boolean skyzer$parachute(boolean original, Player player) {
        return original || (Space.active(player.level())
                && SpaceEquipment.of(player).map(eq -> eq.hasModule(ModuleKind.PARACHUTE)).orElse(false));
    }
}
