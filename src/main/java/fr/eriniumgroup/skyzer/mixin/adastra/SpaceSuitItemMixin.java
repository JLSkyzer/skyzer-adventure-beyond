package fr.eriniumgroup.skyzer.mixin.adastra;

import earth.terrarium.adastra.common.items.armor.SpaceSuitItem;
import fr.eriniumgroup.skyzer.space.Space;
import fr.eriniumgroup.skyzer.space.equipment.EquipmentRules;
import fr.eriniumgroup.skyzer.space.equipment.SpaceEquipment;
import fr.eriniumgroup.skyzer.space.equipment.ThermalProtection;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Un seul besoin : pour un joueur, la combinaison et l'oxygène se lisent dans l'Équipement spatial et non dans
 * l'armure. Tout autre être vivant, et le jeu entier quand l'espace est coupé, gardent le code d'Ad Astra.
 */
@Mixin(value = SpaceSuitItem.class, remap = false)
public abstract class SpaceSuitItemMixin {

    @Inject(method = "hasFullSet(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/tags/TagKey;)Z",
            at = @At("HEAD"), cancellable = true, require = 1)
    private static void skyzer$fullSet(LivingEntity entity, TagKey<Item> tag, CallbackInfoReturnable<Boolean> cir) {
        if (!(entity instanceof Player p) || !Space.active(p.level())) {
            return;
        }
        SpaceEquipment eq = SpaceEquipment.of(p).orElse(null);
        if (eq == null) {
            cir.setReturnValue(false);
        } else if (Space.HEAT_ARMOR.equals(tag)) {
            cir.setReturnValue(ThermalProtection.heatProtected(eq));
        } else if (Space.FREEZE_ARMOR.equals(tag)) {
            cir.setReturnValue(ThermalProtection.freezeProtected(eq));
        } else {
            cir.setReturnValue(eq.fullSuit(tag));
        }
    }

    @Inject(method = "getOxygenAmount(Lnet/minecraft/world/entity/Entity;)J", at = @At("HEAD"), cancellable = true,
            require = 1)
    private static void skyzer$oxygen(Entity entity, CallbackInfoReturnable<Long> cir) {
        if (entity instanceof Player p && Space.active(p.level())) {
            cir.setReturnValue(SpaceEquipment.of(p)
                    .map(eq -> EquipmentRules.breathableAmount(eq.oxygenState(Space.SUITS))).orElse(0L));
        }
    }

    /** Une combinaison portée en armure ou rangée ne consomme ni ne fournit rien (le vol du jet suit s'arrête là). */
    @Inject(method = "inventoryTick", at = @At("HEAD"), cancellable = true, require = 1, remap = true)
    private void skyzer$noArmorTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected,
                                    CallbackInfo ci) {
        if (entity instanceof Player && Space.active(level)) {
            ci.cancel();
        }
    }
}
