package fr.eriniumgroup.skyzer.fusion;

import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Recette de Fusion. Le conteneur : cases 0-5 les entrées, 6-8 les trois Cœurs (catalyseurs jamais consommés).
 */
public record FusionRecipe(ResourceLocation id, List<CountedIngredient> inputs, boolean requiresHearts, long mana,
                           long energy, int minRpm, int time, ItemStack result) implements Recipe<Container> {

    public static final int INPUT_SLOTS = 6;
    public static final int HEART_SLOTS = 3;

    public FusionProcess.Requirement requirement() {
        return new FusionProcess.Requirement(mana, energy, minRpm, time);
    }

    /** Ce qu'il faut prélever dans les cases d'entrée, ou vide si la recette ne correspond pas. */
    public Optional<int[][]> plan(Container container) {
        if (requiresHearts) {
            for (int i = 0; i < HEART_SLOTS; i++) {
                if (container.getItem(INPUT_SLOTS + i).isEmpty()) {
                    return Optional.empty();
                }
            }
        }
        List<ItemStack> slots = new ArrayList<>();
        for (int i = 0; i < INPUT_SLOTS; i++) {
            slots.add(container.getItem(i));
        }
        List<Predicate<ItemStack>> tests = new ArrayList<>();
        int[] counts = new int[inputs.size()];
        for (int i = 0; i < inputs.size(); i++) {
            CountedIngredient in = inputs.get(i);
            tests.add(s -> in.ingredient().test(s));
            counts[i] = in.count();
        }
        return FusionMatcher.match(slots, ItemStack::getCount, tests, counts);
    }

    @Override
    public boolean matches(Container container, Level level) {
        return plan(container).isPresent();
    }

    @Override
    public ItemStack assemble(Container container, RegistryAccess access) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess access) {
        return result;
    }

    @Override
    public boolean isSpecial() {
        // pas dans le livre de recettes vanilla
        return true;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return FusionContent.SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return FusionContent.TYPE.get();
    }
}
