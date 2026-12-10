package fr.eriniumgroup.skyzer.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.eriniumgroup.skyzer.client.space.ClientEquipmentCache;
import fr.eriniumgroup.skyzer.space.Space;
import fr.eriniumgroup.skyzer.space.equipment.Appearance;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Apparence « combinaison » : la couche d'armure dessine la pièce de l'Équipement à la place de l'armure, avec tout
 * son rendu habituel (modèles des mods, teinture, reflet).
 */
@Mixin(HumanoidArmorLayer.class)
public abstract class HumanoidArmorLayerMixin {

    @WrapOperation(method = "renderArmorPiece", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack skyzer$suit(LivingEntity entity, EquipmentSlot slot, Operation<ItemStack> original) {
        if (Space.clientActive && entity instanceof Player) {
            ClientEquipmentCache.Entry entry = ClientEquipmentCache.get(entity.getId());
            int index = switch (slot) {
                case HEAD -> 0;
                case CHEST -> 1;
                case LEGS -> 2;
                case FEET -> 3;
                default -> -1;
            };
            if (entry != null && entry.appearance() == Appearance.SUIT && index >= 0 && index < entry.stacks().size()
                    && !entry.stacks().get(index).isEmpty()) {
                return entry.stacks().get(index);
            }
        }
        return original.call(entity, slot);
    }
}
