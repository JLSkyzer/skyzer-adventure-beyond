package fr.eriniumgroup.skyzer.space.equipment;

import earth.terrarium.adastra.common.items.GasTankItem;
import earth.terrarium.adastra.common.registry.ModFluids;
import earth.terrarium.adastra.common.utils.FluidUtils;
import earth.terrarium.botarium.common.fluid.FluidConstants;
import earth.terrarium.botarium.common.fluid.base.FluidContainer;
import earth.terrarium.botarium.common.fluid.base.FluidHolder;
import earth.terrarium.botarium.common.fluid.base.ItemFluidContainer;
import earth.terrarium.botarium.common.item.ItemStackHolder;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

/** Lecture et écriture des réservoirs (millibuckets) ; la pile passée est modifiée sur place. */
public final class EquipmentItems {

    public static final TagKey<Item> MASKS = ItemTags.create(SkyzerBeyond.id("oxygen_masks"));
    public static final TagKey<Item> HARNESSES = ItemTags.create(SkyzerBeyond.id("oxygen_harnesses"));
    public static final TagKey<Fluid> OXYGEN = FluidTags.create(new ResourceLocation("ad_astra", "oxygen"));

    private EquipmentItems() {}

    public static boolean isTank(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof GasTankItem)) {
            return false;
        }
        FluidHolder held = FluidUtils.getTank(stack);
        return held.isEmpty() || held.is(OXYGEN);
    }

    /** Oxygène contenu, en mB (0 pour tout ce qui n'est pas un réservoir d'oxygène). */
    public static long oxygen(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof GasTankItem)) {
            return 0;
        }
        FluidHolder held = FluidUtils.getTank(stack);
        return held.isEmpty() || !held.is(OXYGEN) ? 0 : FluidConstants.toMillibuckets(held.getFluidAmount());
    }

    public static long capacity(ItemStack stack) {
        return isTank(stack) ? FluidConstants.toMillibuckets(FluidUtils.getTankCapacity(stack)) : 0;
    }

    /** Retire au plus {@code mb} ; rend la quantité retirée. */
    public static long drain(ItemStack stack, long mb) {
        long amount = Math.min(mb, oxygen(stack));
        if (amount <= 0) {
            return 0;
        }
        ItemStackHolder holder = new ItemStackHolder(stack);
        ItemFluidContainer container = FluidContainer.of(holder);
        FluidHolder held = FluidUtils.getTank(stack);
        FluidHolder taken = container.extractFluid(held.copyWithAmount(FluidConstants.fromMillibuckets(amount)), false);
        write(stack, holder);
        return FluidConstants.toMillibuckets(taken.getFluidAmount());
    }

    /** Ajoute au plus {@code mb} d'oxygène ; rend la quantité ajoutée. */
    public static long fill(ItemStack stack, long mb) {
        if (mb <= 0 || !isTank(stack)) {
            return 0;
        }
        ItemStackHolder holder = new ItemStackHolder(stack);
        ItemFluidContainer container = FluidContainer.of(holder);
        FluidHolder held = FluidUtils.getTank(stack);
        Fluid fluid = held.isEmpty() ? ModFluids.OXYGEN.get() : held.getFluid();
        long in = container.insertFluid(FluidHolder.ofMillibuckets(fluid, mb), false);
        write(stack, holder);
        return FluidConstants.toMillibuckets(in);
    }

    private static void write(ItemStack stack, ItemStackHolder holder) {
        if (holder.isDirty()) {
            stack.setTag(holder.getStack().getTag());
        }
    }
}
