package fr.eriniumgroup.skyzer.contracts.gen;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Photographie du contenu du jeu, sans aucune classe de Minecraft : elle est prise sur le thread serveur puis
 * calculée ailleurs. {@code blockItem} : bloc → objet ; {@code blockTags} : tag de bloc → blocs.
 */
public record ContentSnapshot(Map<String, ItemInfo> items, Map<String, Set<String>> itemTags, Set<String> fluidTags,
                              List<RecipeEntry> recipes, List<LootSource> loot, WorldInfo world,
                              Set<String> tradeResults, Map<String, String> blockItem,
                              Map<String, Set<String>> blockTags) {

    public ContentSnapshot(Map<String, ItemInfo> items, Map<String, Set<String>> itemTags, Set<String> fluidTags,
                           List<RecipeEntry> recipes, List<LootSource> loot, WorldInfo world, Set<String> tradeResults,
                           Map<String, String> blockItem) {
        this(items, itemTags, fluidTags, recipes, loot, world, tradeResults, blockItem, Map.of());
    }
}
