package fr.eriniumgroup.skyzer.exchange.common;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

/** Correspondance entre le modèle d'une offre ou d'un ordre et un objet réel. */
public final class ItemMatcher {

    private ItemMatcher() {}

    /**
     * Même objet. Avec {@code matchNbt}, mêmes données exactement ; sans, tout objet ni abîmé ni enchanté (même règle
     * que le rachat du Comptoir, §7.2) et vide : un contenant rempli partirait avec son contenu sans que le vendeur
     * l'ait voulu.
     */
    public static boolean matches(ItemStack template, boolean matchNbt, ItemStack candidate) {
        if (template.isEmpty() || candidate.isEmpty() || !candidate.is(template.getItem())) {
            return false;
        }
        if (matchNbt) {
            return ItemStack.isSameItemSameTags(template, candidate);
        }
        return !candidate.isDamaged() && EnchantmentHelper.getEnchantments(candidate).isEmpty() && !holdsContents(candidate);
    }

    /** Données de bloc portées par l'objet (boîte de Shulker, réservoir) ou inventaire exposé (sac à dos). */
    private static boolean holdsContents(ItemStack s) {
        if (s.getTag() != null && s.getTag().contains("BlockEntityTag")) {
            return true;
        }
        var handler = s.getCapability(ForgeCapabilities.ITEM_HANDLER).resolve().orElse(null);
        if (handler != null) {
            for (int i = 0; i < handler.getSlots(); i++) {
                if (!handler.getStackInSlot(i).isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Copie de 1 ; sans {@code matchNbt}, les données sont retirées. */
    public static ItemStack template(ItemStack src, boolean matchNbt) {
        return matchNbt ? src.copyWithCount(1) : new ItemStack(src.getItem());
    }
}
