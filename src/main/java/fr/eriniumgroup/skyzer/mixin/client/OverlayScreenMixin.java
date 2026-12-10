package fr.eriniumgroup.skyzer.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import earth.terrarium.adastra.client.screens.player.OverlayScreen;
import earth.terrarium.botarium.common.fluid.impl.WrappedItemFluidContainer;
import fr.eriniumgroup.skyzer.space.Space;
import fr.eriniumgroup.skyzer.space.equipment.EquipmentRules;
import fr.eriniumgroup.skyzer.space.equipment.EquipmentSlotKind;
import fr.eriniumgroup.skyzer.space.equipment.SpaceEquipment;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** La jauge d'oxygène d'Ad Astra lit la combinaison de l'Équipement et la somme des réservoirs. */
@Mixin(value = OverlayScreen.class, remap = false)
public abstract class OverlayScreenMixin {

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Inventory;getArmor(I)Lnet/minecraft/world/item/ItemStack;",
            remap = true))
    private static ItemStack skyzer$chest(Inventory inventory, int slot, Operation<ItemStack> original) {
        if (Space.clientActive) {
            return SpaceEquipment.of(inventory.player).map(eq -> eq.get(EquipmentSlotKind.CHEST)).orElse(ItemStack.EMPTY);
        }
        return original.call(inventory, slot);
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Learth/terrarium/botarium/common/fluid/impl/WrappedItemFluidContainer;getTankCapacity(I)J"))
    private static long skyzer$capacity(WrappedItemFluidContainer container, int tank, Operation<Long> original) {
        if (Space.clientActive) {
            long total = SpaceEquipment.of(Minecraft.getInstance().player)
                    .map(eq -> EquipmentRules.breathableCapacity(eq.oxygenState(Space.SUITS))).orElse(0L);
            return Math.max(1, total);
        }
        return original.call(container, tank);
    }
}
