package fr.eriniumgroup.skyzer.client.compat.jei;

import fr.eriniumgroup.skyzer.warehouse.craft.smart.Machines;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/** Ouvre dans JEI tout ce qu'une machine sait faire ; son « + » remplit ensuite la carte. Chargé seulement si JEI est présent. */
public final class MachineRecipes {

    private MachineRecipes() {}

    /** @param machine identifiant d'une machine de l'Entrepôt, avec son outil s'il y en a un */
    public static void open(String machine) {
        IJeiRuntime jei = CardTransfer.Automation.runtime;
        ResourceLocation id = ResourceLocation.tryParse(Machines.shown(machine));
        Block block = id == null ? null : ForgeRegistries.BLOCKS.getValue(id);
        ItemStack stack = block == null ? ItemStack.EMPTY : new ItemStack(block);
        if (jei != null && !stack.isEmpty()) {
            jei.getRecipesGui().show(List.of(jei.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.CATALYST, VanillaTypes.ITEM_STACK, stack)));
        }
    }
}
