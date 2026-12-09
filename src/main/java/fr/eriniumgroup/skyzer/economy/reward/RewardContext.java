package fr.eriniumgroup.skyzer.economy.reward;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Contexte d'une remise : la référence du journal et les objets à livrer à la fin. */
public final class RewardContext {

    private final String ref;
    private final List<ItemStack> items = new ArrayList<>();

    public RewardContext(String ref) {
        this.ref = ref;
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
