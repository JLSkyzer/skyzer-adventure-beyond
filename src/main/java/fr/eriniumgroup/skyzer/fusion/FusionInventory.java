package fr.eriniumgroup.skyzer.fusion;

import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.world.guardian.HeartItem;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;

import javax.annotation.Nonnull;

/** Cases du noyau : 6 entrées, 3 Cœurs (un par Ordre, dans l'ordre), 4 sorties. */
public class FusionInventory extends ItemStackHandler {

    public static final int INPUTS = FusionRecipe.INPUT_SLOTS;
    public static final int FIRST_HEART = INPUTS;
    public static final int FIRST_OUTPUT = FIRST_HEART + FusionRecipe.HEART_SLOTS;
    public static final int OUTPUTS = 4;
    public static final int SIZE = FIRST_OUTPUT + OUTPUTS;

    public FusionInventory() {
        super(SIZE);
    }

    /** Les sorties ne reçoivent que du noyau ({@link #addResult}). */
    @Override
    public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
        if (slot < INPUTS) {
            return true;
        }
        return slot < FIRST_OUTPUT && stack.is(HeartItem.of(SkyzerOrder.values()[slot - FIRST_HEART]));
    }

    @Override
    public int getSlotLimit(int slot) {
        return slot >= FIRST_HEART && slot < FIRST_OUTPUT ? 1 : super.getSlotLimit(slot);
    }

    /** Une pile modifiée sur place (fusion de piles dans un menu) : à signaler comme un changement. */
    public void touch(int slot) {
        onContentsChanged(slot);
    }

    /** Vue des entrées et des Cœurs pour les recettes. */
    public SimpleContainer view() {
        SimpleContainer c = new SimpleContainer(FIRST_OUTPUT);
        for (int i = 0; i < FIRST_OUTPUT; i++) {
            c.setItem(i, getStackInSlot(i).copy());
        }
        return c;
    }

    /** Range le résultat dans les sorties ; faux (sans rien changer en simulation) s'il n'y tient pas en entier. */
    public boolean addResult(ItemStack result, boolean simulate) {
        int left = result.getCount();
        for (int i = FIRST_OUTPUT; i < SIZE && left > 0; i++) {
            ItemStack there = getStackInSlot(i);
            if (!there.isEmpty() && !ItemStack.isSameItemSameTags(there, result)) {
                continue;
            }
            int add = Math.min(left, result.getMaxStackSize() - there.getCount());
            if (add <= 0) {
                continue;
            }
            left -= add;
            if (!simulate) {
                setStackInSlot(i, result.copyWithCount(there.getCount() + add));
            }
        }
        return left == 0;
    }

    /** Prélève le plan d'une recette dans les entrées. */
    public void consume(int[][] plan) {
        for (int[] take : plan) {
            extractItem(take[0], take[1], false);
        }
    }
}
