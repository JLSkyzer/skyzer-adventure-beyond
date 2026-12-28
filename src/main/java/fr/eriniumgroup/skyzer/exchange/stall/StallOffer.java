package fr.eriniumgroup.skyzer.exchange.stall;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * Une offre d'Étal : un modèle d'objet, un lot et son prix.
 *
 * @param left objets encore voulus par une offre de rachat, {@value #NO_LIMIT} sans limite
 * @param doneItems objets déjà échangés
 * @param doneCents argent déjà échangé
 */
public record StallOffer(ItemStack template, boolean matchNbt, int lotSize, long pricePerLotCents, OfferMode mode, int left,
                         long doneItems, long doneCents) {

    public static final int NO_LIMIT = -1;

    public StallOffer(ItemStack template, boolean matchNbt, int lotSize, long pricePerLotCents, OfferMode mode) {
        this(template, matchNbt, lotSize, pricePerLotCents, mode, NO_LIMIT, 0, 0);
    }

    /** Lots que l'offre veut encore racheter. */
    int lotsWanted() {
        return left == NO_LIMIT ? Integer.MAX_VALUE : left / lotSize;
    }

    StallOffer dealt(long items, long cents) {
        return new StallOffer(template, matchNbt, lotSize, pricePerLotCents, mode,
                left == NO_LIMIT ? left : (int) Math.max(0, left - items), doneItems + items, doneCents + cents);
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.put("Item", template.save(new CompoundTag()));
        t.putBoolean("MatchNbt", matchNbt);
        t.putInt("Lot", lotSize);
        t.putLong("Price", pricePerLotCents);
        t.putString("Mode", mode.name());
        t.putInt("Left", left);
        t.putLong("DoneItems", doneItems);
        t.putLong("DoneCents", doneCents);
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
        int left = t.contains("Left") ? Math.max(NO_LIMIT, t.getInt("Left")) : NO_LIMIT;
        return new StallOffer(item, t.getBoolean("MatchNbt"), lot, price, mode, left, t.getLong("DoneItems"), t.getLong("DoneCents"));
    }
}
