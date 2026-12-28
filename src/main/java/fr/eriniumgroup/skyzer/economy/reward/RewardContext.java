package fr.eriniumgroup.skyzer.economy.reward;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

/** Contexte d'une remise : la référence du journal et les objets à livrer à la fin. */
public final class RewardContext {

    private final String ref;
    private final List<ItemStack> items;
    /** Éclats à joindre au courrier ; {@code null} : crédités tout de suite. */
    @Nullable
    private final long[] mailed;

    public RewardContext(String ref) {
        this(ref, new ArrayList<>(), null);
    }

    private RewardContext(String ref, List<ItemStack> items, @Nullable long[] mailed) {
        this.ref = ref;
        this.items = items;
        this.mailed = mailed;
    }

    /** Tout ce qui peut partir au courrier y part : objets et Éclats. */
    static RewardContext mail(String ref) {
        return new RewardContext(ref, new ArrayList<>(), new long[1]);
    }

    /** Même remise, référence précisée (lot tiré d'une table). */
    public RewardContext child(String more) {
        return new RewardContext(ref + more, items, mailed);
    }

    /** Vrai si ces Éclats partiront avec le courrier ; faux : à créditer par l'appelant. */
    public boolean mailCents(long cents) {
        if (mailed == null) {
            return false;
        }
        mailed[0] = Math.min(fr.eriniumgroup.skyzer.economy.Money.MAX_CENTS, mailed[0] + cents);
        return true;
    }

    long cents() {
        return mailed == null ? 0 : mailed[0];
    }

    public String ref() {
        return ref;
    }

    public void giveItem(ItemStack s) {
        if (!s.isEmpty()) {
            items.add(s);
        }
    }

    public List<ItemStack> items() {
        return items;
    }
}
