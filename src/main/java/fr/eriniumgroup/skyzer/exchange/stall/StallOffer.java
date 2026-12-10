package fr.eriniumgroup.skyzer.exchange.stall;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** Une offre d'Étal : un modèle d'objet, un lot et son prix. */
public record StallOffer(ItemStack template, boolean matchNbt, int lotSize, long pricePerLotCents, OfferMode mode) {

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.put("Item", template.save(new CompoundTag()));
        t.putBoolean("MatchNbt", matchNbt);
        t.putInt("Lot", lotSize);
        t.putLong("Price", pricePerLotCents);
        t.putString("Mode", mode.name());
        return t;
    }

    /** {@code null} si l'offre n'a plus de sens (objet disparu avec un mod, valeurs invalides). */
    public static StallOffer load(CompoundTag t) {
        ItemStack item = ItemStack.of(t.getCompound("Item"));
        int lot = t.getInt("Lot");
        long price = t.getLong("Price");
        if (item.isEmpty() || lot <= 0 || price <= 0) {
            return null;
        }
        OfferMode mode = "BUY".equals(t.getString("Mode")) ? OfferMode.BUY : OfferMode.SELL;
        return new StallOffer(item, t.getBoolean("MatchNbt"), lot, price, mode);
    }
}
