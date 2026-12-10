package fr.eriniumgroup.skyzer.codex;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** Piles du Codex. Aucune validation à la création : une collection inconnue donne un fragment refusé à la lecture. */
public final class CodexItems {

    private CodexItems() {}

    /** Un fragment ; {@code index} à partir de 0. */
    public static ItemStack fragment(String collection, int index) {
        ItemStack stack = new ItemStack(CodexContent.FRAGMENT.get());
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString(CodexFragmentItem.COLLECTION, collection);
        tag.putInt(CodexFragmentItem.INDEX, index);
        return stack;
    }

    /** Un plan qui rendra {@code result}. */
    public static ItemStack plan(ItemStack result) {
        ItemStack stack = new ItemStack(CodexContent.PLAN.get());
        stack.getOrCreateTag().put(CodexPlanItem.RESULT, result.save(new CompoundTag()));
        return stack;
    }
}
