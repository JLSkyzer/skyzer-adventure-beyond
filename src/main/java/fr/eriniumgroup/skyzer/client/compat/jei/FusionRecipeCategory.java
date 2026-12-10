package fr.eriniumgroup.skyzer.client.compat.jei;

import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.fusion.CountedIngredient;
import fr.eriniumgroup.skyzer.fusion.FusionContent;
import fr.eriniumgroup.skyzer.fusion.FusionRecipe;
import fr.eriniumgroup.skyzer.world.guardian.HeartItem;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.List;

/** Catégorie JEI de la Fusion : entrées, Cœurs, résultat, et les quantités de mana, FE et vitesse. */
public final class FusionRecipeCategory implements IRecipeCategory<FusionRecipe> {

    public static final RecipeType<FusionRecipe> TYPE = RecipeType.create("skyzer_beyond", "fusion", FusionRecipe.class);

    private final IDrawable icon;

    public FusionRecipeCategory(IGuiHelper gui) {
        icon = gui.createDrawableItemStack(new ItemStack(FusionContent.CORE.get()));
    }

    @Override
    public RecipeType<FusionRecipe> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("skyzer_beyond.fusion.jei.title");
    }

    @Override
    public int getWidth() {
        return 150;
    }

    @Override
    public int getHeight() {
        return 86;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, FusionRecipe recipe, IFocusGroup focuses) {
        List<CountedIngredient> inputs = recipe.inputs();
        for (int i = 0; i < inputs.size(); i++) {
            CountedIngredient in = inputs.get(i);
            List<ItemStack> stacks = Arrays.stream(in.ingredient().getItems()).map(s -> s.copyWithCount(in.count())).toList();
            builder.addSlot(RecipeIngredientRole.INPUT, 1 + (i % 3) * 18, 1 + (i / 3) * 18).addItemStacks(stacks);
        }
        if (recipe.requiresHearts()) {
            for (SkyzerOrder order : SkyzerOrder.values()) {
                builder.addSlot(RecipeIngredientRole.CATALYST, 1 + order.ordinal() * 18, 39)
                        .addItemStack(new ItemStack(HeartItem.of(order)));
            }
        }
        builder.addSlot(RecipeIngredientRole.OUTPUT, 125, 10).addItemStack(recipe.result());
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, FusionRecipe recipe, IFocusGroup focuses) {
        builder.addAnimatedRecipeArrow(Math.max(20, recipe.time())).setPosition(78, 10);
        builder.addText(Component.translatable("skyzer_beyond.fusion.jei.cost", recipe.mana(), recipe.energy()), 150, 10)
                .setPosition(1, 61);
        builder.addText(Component.translatable("skyzer_beyond.fusion.jei.speed", recipe.minRpm(),
                recipe.time() / 20), 150, 10).setPosition(1, 73);
    }
}
