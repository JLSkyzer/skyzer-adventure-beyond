package fr.eriniumgroup.skyzer.space.suit;

import earth.terrarium.adastra.common.items.armor.SpaceSuitItem;
import fr.eriniumgroup.skyzer.space.equipment.EquipmentItems;
import earth.terrarium.adastra.common.utils.FluidUtils;
import earth.terrarium.botarium.common.fluid.FluidConstants;
import earth.terrarium.botarium.common.fluid.base.FluidContainer;
import earth.terrarium.botarium.common.fluid.base.FluidHolder;
import earth.terrarium.botarium.common.item.ItemStackHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/**
 * Combinaison de Fusion. Seul le plastron a une réserve (8 000 mB), qui remplit les réservoirs de l'Équipement sans
 * jamais alimenter directement la respiration.
 */
public class FusionSuitItem extends SpaceSuitItem {

    public static final long RESERVE_MB = 8000;

    public FusionSuitItem(ArmorItem.Type type, Properties properties) {
        super(FusionArmorMaterial.INSTANCE, type,
                type == ArmorItem.Type.CHESTPLATE ? FluidConstants.fromMillibuckets(RESERVE_MB) : 0, properties);
    }

    /**
     * Ad Astra injecte dans sa combinaison un {@code getArmorTexture} qui impose sa propre texture (64×64) à tout objet
     * du tag {@code ad_astra:space_suits} : sans ceci elle se plaque sur le modèle d'armure 64×32 de la Fusion.
     */
    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        int layer = slot == EquipmentSlot.LEGS ? 2 : 1;
        return "skyzer_beyond:textures/models/armor/fusion_suit_layer_" + layer
                + (type == null ? "" : "_" + type) + ".png";
    }

    public static long reserve(ItemStack stack) {
        if (!(stack.getItem() instanceof FusionSuitItem)) {
            return 0;
        }
        FluidHolder held = FluidUtils.getTank(stack);
        return held.isEmpty() || !held.is(EquipmentItems.OXYGEN) ? 0 : FluidConstants.toMillibuckets(held.getFluidAmount());
    }

    public static void drainReserve(ItemStack stack, long mb) {
        long amount = Math.min(mb, reserve(stack));
        if (amount <= 0) {
            return;
        }
        ItemStackHolder holder = new ItemStackHolder(stack);
        FluidHolder held = FluidUtils.getTank(stack);
        FluidContainer.of(holder).extractFluid(held.copyWithAmount(FluidConstants.fromMillibuckets(amount)), false);
        if (holder.isDirty()) {
            stack.setTag(holder.getStack().getTag());
        }
    }
}
