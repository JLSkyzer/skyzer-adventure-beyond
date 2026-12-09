package fr.eriniumgroup.skyzer.economy;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** Pièce ou billet-cristal : aucune recette, aucun traitement à la mort. */
public final class CurrencyItem extends Item {

    private final Denomination denomination;

    public CurrencyItem(Denomination d) {
        super(new Item.Properties().stacksTo(64).rarity(d.isBill() ? Rarity.UNCOMMON : Rarity.COMMON));
        this.denomination = d;
    }

    public Denomination denomination() {
        return denomination;
    }
}
