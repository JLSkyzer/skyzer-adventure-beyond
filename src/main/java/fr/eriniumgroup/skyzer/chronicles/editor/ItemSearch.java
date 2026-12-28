package fr.eriniumgroup.skyzer.chronicles.editor;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Recherche d'objets du sélecteur : identifiant ou clé de traduction, {@code @mod} pour filtrer par mod. */
public final class ItemSearch {

    public static final int PAGE_SIZE = 48;

    public record Page(List<ResourceLocation> ids, int page, int pages, int total) {}

    private ItemSearch() {}

    public static Page search(String query, int page) {
        return search(query, page, Set.of());
    }

    /** {@code named} : ce que le jeu du demandeur a trouvé dans les noms affichés, dans sa langue. */
    public static Page search(String query, int page, Set<ResourceLocation> named) {
        List<String> words = Arrays.stream(query.toLowerCase(Locale.ROOT).trim().split("\\s+")).filter(w -> !w.isEmpty())
                .toList();
        List<ResourceLocation> found = new ArrayList<>();
        for (Map.Entry<net.minecraft.resources.ResourceKey<Item>, Item> e : ForgeRegistries.ITEMS.getEntries()) {
            ResourceLocation id = e.getKey().location();
            if (e.getValue() != Items.AIR && (named.contains(id) || matches(words, id, e.getValue().getDescriptionId()))) {
                found.add(id);
            }
        }
        found.sort(ResourceLocation::compareNamespaced);
        int pages = Math.max(1, (found.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int p = Math.max(0, Math.min(page, pages - 1));
        int from = p * PAGE_SIZE;
        return new Page(List.copyOf(found.subList(from, Math.min(found.size(), from + PAGE_SIZE))), p, pages, found.size());
    }

    private static boolean matches(List<String> words, ResourceLocation id, String descriptionId) {
        String full = id.toString();
        String key = descriptionId.toLowerCase(Locale.ROOT);
        for (String w : words) {
            boolean ok = w.startsWith("@") ? id.getNamespace().startsWith(w.substring(1))
                    : full.contains(w) || key.contains(w);
            if (!ok) {
                return false;
            }
        }
        return true;
    }
}
