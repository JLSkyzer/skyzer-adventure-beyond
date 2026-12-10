package fr.eriniumgroup.skyzer.shop;

import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.catalog.ItemMatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;

/** Règle de rachat : correspondance d'objet, puis refus des objets endommagés ou enchantés sauf article qui le prévoit. */
public final class Buyback {

    private Buyback() {}

    public static boolean accepts(Article a, ItemStack s) {
        if (s.isEmpty() || !BuiltInRegistries.ITEM.getKey(s.getItem()).equals(a.item())) {
            return false;
        }
        if (a.match() == ItemMatch.STRICT && !sameTag(a, s)) {
            return false;
        }
        if (s.isDamaged() && !a.acceptDamaged()) {
            return false;
        }
        return !(s.isEnchanted() && !a.acceptEnchanted());
    }

    /**
     * L'article de rachat {@code buyback} peut-il reprendre ce que vend {@code sold} ? Même objet et NBT compatible ;
     * les dégâts ne sont pas regardés (le plafond du rachat préfère être trop strict).
     */
    public static boolean takesGoodsOf(Article buyback, Article sold) {
        return buyback.item().equals(sold.item())
                && (buyback.match() == ItemMatch.ID
                || Objects.equals(stripped(buyback, sold.nbt().orElse(null)), stripped(buyback, buyback.nbt().orElse(null))));
    }

    /**
     * NBT égaux, absent = absent. Les marques que les drapeaux de l'article autorisent (dégâts, enchantements) et le coût
     * de réparation, artefact de l'enclume, ne comptent pas.
     */
    private static boolean sameTag(Article a, ItemStack s) {
        return Objects.equals(stripped(a, s.getTag()), stripped(a, a.nbt().orElse(null)));
    }

    private static CompoundTag stripped(Article a, CompoundTag tag) {
        if (tag == null) {
            return null;
        }
        CompoundTag c = tag.copy();
        c.remove("RepairCost");
        if (a.acceptDamaged()) {
            c.remove("Damage");
        }
        if (a.acceptEnchanted()) {
            c.remove("Enchantments");
            c.remove("StoredEnchantments");
        }
        return c.isEmpty() ? null : c;
    }
}
