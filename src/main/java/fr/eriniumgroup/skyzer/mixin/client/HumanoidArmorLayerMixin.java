package fr.eriniumgroup.skyzer.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.eriniumgroup.skyzer.client.space.ClientEquipmentCache;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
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
        ItemStack suit = ClientEquipmentCache.suit(entity, slot);
        if (suit != null) {
            return suit;
        }
        return original.call(entity, slot);
    }
}
