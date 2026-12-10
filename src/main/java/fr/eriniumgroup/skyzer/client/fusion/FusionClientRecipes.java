package fr.eriniumgroup.skyzer.client.fusion;

import fr.eriniumgroup.skyzer.fusion.FusionContent;
import fr.eriniumgroup.skyzer.fusion.FusionRecipe;
import net.minecraft.client.Minecraft;

import java.util.Comparator;
import java.util.List;

/** Recettes de Fusion reçues du serveur, pour JEI. */
public final class FusionClientRecipes {

    private FusionClientRecipes() {}

    public static List<FusionRecipe> all() {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return List.of();
        }
        return level.getRecipeManager().getAllRecipesFor(FusionContent.TYPE.get()).stream()
                .sorted(Comparator.comparing(r -> r.getId().toString())).toList();
    }
}
