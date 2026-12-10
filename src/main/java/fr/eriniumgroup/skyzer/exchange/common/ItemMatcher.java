package fr.eriniumgroup.skyzer.exchange.common;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.TippedArrowItem;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

/** Correspondance entre le modèle d'une offre ou d'un ordre et un objet réel (Étals et ordres d'achat). */
public final class ItemMatcher {

    private ItemMatcher() {}

    /** Objets dont toute la valeur est dans les données : un ordre ou une offre exige le modèle exact. */
    public static boolean needsExact(Item item) {
        return item instanceof PotionItem || item instanceof TippedArrowItem || item instanceof EnchantedBookItem;
    }

    /**
     * Même objet. Avec {@code matchNbt}, mêmes données exactement ; sans, seulement un objet comme neuf : aucune donnée
     * (ou celles d'un objet neuf), aucun contenu, fluide ou énergie en plus. Sinon une boîte pleine ou une batterie
     * chargée partirait au prix du vide sans que le vendeur l'ait voulu.
     */
    public static boolean matches(ItemStack template, boolean matchNbt, ItemStack candidate) {
        if (template.isEmpty() || candidate.isEmpty() || !candidate.is(template.getItem())) {
            return false;
        }
        if (matchNbt) {
            return ItemStack.isSameItemSameTags(template, candidate);
        }
        if (needsExact(candidate.getItem())) {
            return false;
        }
        ItemStack fresh = new ItemStack(candidate.getItem());
        return plainTag(candidate.getTag(), fresh.getTag()) && !holdsContents(candidate, fresh);
    }

    private static boolean plainTag(CompoundTag tag, CompoundTag fresh) {
        if (tag == null || tag.equals(fresh)) {
            return true;
        }
        CompoundTag rest = tag.copy();
        if (rest.getInt("Damage") == 0) {
            rest.remove("Damage");
        }
        return rest.isEmpty();
    }

    /**
     * Inventaire exposé (sac à dos), fluide ou énergie portés par capacité. Le contenu d'un objet neuf fait partie de
     * son identité (seau d'eau) et reste accepté.
     */
    private static boolean holdsContents(ItemStack s, ItemStack fresh) {
        var items = s.getCapability(ForgeCapabilities.ITEM_HANDLER).resolve().orElse(null);
        if (items != null) {
            for (int i = 0; i < items.getSlots(); i++) {
                if (!items.getStackInSlot(i).isEmpty()) {
                    return true;
                }
            }
        }
        var fluids = s.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).resolve().orElse(null);
        if (fluids != null) {
            var base = fresh.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).resolve().orElse(null);
            for (int i = 0; i < fluids.getTanks(); i++) {
                var in = fluids.getFluidInTank(i);
                if (!in.isEmpty() && (base == null || i >= base.getTanks() || !in.isFluidStackIdentical(base.getFluidInTank(i)))) {
                    return true;
                }
            }
        }
        var energy = s.getCapability(ForgeCapabilities.ENERGY).resolve().orElse(null);
        if (energy != null) {
            var base = fresh.getCapability(ForgeCapabilities.ENERGY).resolve().orElse(null);
            return energy.getEnergyStored() > (base == null ? 0 : base.getEnergyStored());
        }
        return false;
    }

    /** Copie de 1 ; sans {@code matchNbt}, les données sont retirées. */
    public static ItemStack template(ItemStack src, boolean matchNbt) {
        return matchNbt ? src.copyWithCount(1) : new ItemStack(src.getItem());
    }
}
