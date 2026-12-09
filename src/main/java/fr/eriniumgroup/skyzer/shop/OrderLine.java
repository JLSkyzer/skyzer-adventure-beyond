package fr.eriniumgroup.skyzer.shop;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/** Ligne d'une commande : article, objet, quantité et montant de la ligne en centimes. */
public record OrderLine(String articleId, ResourceLocation item, int count, long cents) {

    public CompoundTag toTag() {
        CompoundTag t = new CompoundTag();
        t.putString("Article", articleId);
        t.putString("Item", item.toString());
        t.putInt("Count", count);
        t.putLong("Cents", cents);
        return t;
    }

    public static OrderLine fromTag(CompoundTag t) {
        ResourceLocation item = ResourceLocation.tryParse(t.getString("Item"));
        return new OrderLine(t.getString("Article"), item == null ? new ResourceLocation("minecraft", "air") : item,
                t.getInt("Count"), t.getLong("Cents"));
    }
}
