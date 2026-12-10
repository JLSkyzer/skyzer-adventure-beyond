package fr.eriniumgroup.skyzer.vigie;

import fr.eriniumgroup.skyzer.vigie.logic.SearchText;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Recherche d'objets côté serveur, sur l'identifiant et le nom connu du serveur (anglais). La page filtre en plus sur
 * les noms traduits qu'elle reçoit : le serveur ne connaît pas la langue du joueur.
 */
public final class ItemNames {

    private static final Map<ResourceLocation, String> HAYSTACKS = new ConcurrentHashMap<>();
    private static List<ResourceLocation> sorted;

    private ItemNames() {}

    /** {@code needle} déjà normalisé ({@link SearchText#normalize}) ; vide = tout. */
    public static boolean matches(ResourceLocation id, String needle) {
        return needle.isEmpty() || haystack(id).contains(needle);
    }

    private static String haystack(ResourceLocation id) {
        String cached = HAYSTACKS.get(id);
        if (cached != null) {
            return cached;
        }
        Item item = ForgeRegistries.ITEMS.getValue(id);
        if (item == null || item == Items.AIR) {
            return id.toString(); // pas mis en cache : la table reste bornée par le registre
        }
        String text = SearchText.normalize(id + " " + Language.getInstance().getOrDefault(item.getDescriptionId()));
        HAYSTACKS.put(id, text);
        return text;
    }

    /** Page du registre des objets, triée par identifiant. */
    public static List<ResourceLocation> search(String query, int page, int pageSize) {
        String needle = SearchText.normalize(query);
        return all().stream().filter(id -> matches(id, needle))
                .skip((long) Math.max(0, page) * pageSize)
                .limit(pageSize)
                .toList();
    }

    private static synchronized List<ResourceLocation> all() {
        if (sorted == null) {
            List<ResourceLocation> ids = new ArrayList<>();
            for (ResourceLocation id : ForgeRegistries.ITEMS.getKeys()) {
                if (ForgeRegistries.ITEMS.getValue(id) != Items.AIR) {
                    ids.add(id);
                }
            }
            ids.sort(ResourceLocation::compareNamespaced);
            sorted = List.copyOf(ids);
        }
        return sorted;
    }
}
