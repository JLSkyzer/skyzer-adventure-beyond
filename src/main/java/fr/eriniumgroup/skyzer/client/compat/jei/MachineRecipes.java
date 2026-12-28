package fr.eriniumgroup.skyzer.client.compat.jei;

import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item;
import mezz.jei.api.recipe.RecipeType;
import fr.eriniumgroup.skyzer.warehouse.craft.smart.Machines;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/** Ouvre dans JEI tout ce qu'une machine sait faire ; son « + » remplit ensuite la carte. Chargé seulement si JEI est présent. */
public final class MachineRecipes {

    private MachineRecipes() {}

    /** Recettes ou usages de cet objet si la touche est celle de JEI. */
    public static boolean lookUp(ItemStack stack, int key, int scan) {
        IJeiRuntime jei = CardTransfer.Automation.runtime;
        if (jei == null) {
            return false;
        }
        var pressed = com.mojang.blaze3d.platform.InputConstants.getKey(key, scan);
        boolean recipe = jei.getKeyMappings().getShowRecipe().isActiveAndMatches(pressed);
        if (!recipe && !jei.getKeyMappings().getShowUses().isActiveAndMatches(pressed)) {
            return false;
        }
        jei.getRecipesGui().show(jei.getJeiHelpers().getFocusFactory().createFocus(recipe ? RecipeIngredientRole.OUTPUT : RecipeIngredientRole.INPUT, VanillaTypes.ITEM_STACK, stack));
        return true;
    }

    /** Les recettes qui donnent cet objet. */
    public static void show(ItemStack stack) {
        IJeiRuntime jei = CardTransfer.Automation.runtime;
        if (jei != null && !stack.isEmpty()) {
            jei.getRecipesGui().show(jei.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, stack));
        }
    }

    /**
     * @param machine identifiant d'une machine de l'Entrepôt, avec son outil s'il y en a un
     * @param show    objet qui la montre, quand son bloc n'en a pas
     */
    public static void open(String machine, String show) {
        IJeiRuntime jei = CardTransfer.Automation.runtime;
        if (jei == null) {
            return;
        }
        ResourceLocation uid = ResourceLocation.tryParse(machine);
        List<RecipeType<?>> line = uid == null ? List.of() : jei.getJeiHelpers().getAllRecipeTypes().filter(t -> t.getUid().equals(uid)).toList();
        if (!line.isEmpty()) {
            jei.getRecipesGui().showTypes(line);
            return;
        }
        // l'outil dit mieux que le bloc ce que la machine fait
        String[] parts = Machines.cold(machine).split("\\" + Machines.TOOL);
        for (String id : List.of(parts.length > 1 ? parts[1] : parts[0], parts[0], show)) {
            ResourceLocation at = ResourceLocation.tryParse(id);
            Item item = at == null ? null : ForgeRegistries.ITEMS.getValue(at);
            if (item != null && item != Items.AIR) {
                jei.getRecipesGui().show(List.of(jei.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.CATALYST, VanillaTypes.ITEM_STACK, new ItemStack(item))));
                return;
            }
        }
    }
}
