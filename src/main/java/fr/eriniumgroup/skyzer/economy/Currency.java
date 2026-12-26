package fr.eriniumgroup.skyzer.economy;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Passerelle objets ⇄ centimes. */
public final class Currency {

    private Currency() {}

    public static boolean isCurrency(ItemStack s) {
        return s.getItem() instanceof CurrencyItem;
    }

    /** Valeur × nombre ; 0 si la pile n'est pas de la monnaie. */
    public static long valueOf(ItemStack s) {
        return s.getItem() instanceof CurrencyItem c ? c.denomination().value() * s.getCount() : 0;
    }

    public static boolean representable(long cents) {
        return cents > 0 && CurrencyMath.greedy(cents, EconomyConfig.values()) != null;
    }

    /** Piles de 64 au plus, de la plus grande coupure à la plus petite. */
    public static List<ItemStack> change(long cents) {
        long[] counts = CurrencyMath.greedy(cents, EconomyConfig.values());
        if (cents <= 0 || counts == null) {
            throw new IllegalArgumentException("amount cannot be represented: " + cents);
        }
        List<ItemStack> out = new ArrayList<>();
        Denomination[] d = Denomination.values();
        for (int i = d.length - 1; i >= 0; i--) {
            long n = counts[i];
            while (n > 0) {
                int c = (int) Math.min(64, n);
                out.add(new ItemStack(EconomyContent.CURRENCY.get(d[i]).get(), c));
                n -= c;
            }
        }
        return out;
    }
}
