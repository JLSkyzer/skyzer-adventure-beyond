package fr.eriniumgroup.skyzer.fusion;

import net.minecraft.world.item.crafting.Ingredient;

/** Ingrédient d'une recette de Fusion et sa quantité. */
public record CountedIngredient(Ingredient ingredient, int count) {
}
