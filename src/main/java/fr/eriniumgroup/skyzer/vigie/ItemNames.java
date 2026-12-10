package fr.eriniumgroup.skyzer.vigie;

import fr.eriniumgroup.skyzer.vigie.logic.SearchText;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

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

    /** Page du registre des objets : les noms les plus proches d'abord, Minecraft avant les mods. */
    public static List<ResourceLocation> search(String query, int page, int pageSize) {
        String needle = SearchText.normalize(query);
        Stream<ResourceLocation> found = all().stream().filter(id -> matches(id, needle));
        if (!needle.isEmpty()) {
            found = found.sorted(relevance(needle));
        }
        return found
                .skip((long) Math.max(0, page) * pageSize)
                .limit(pageSize)
                .toList();
    }

    /** Chemin exact, puis chemin commençant par la recherche, puis le reste ; le tri d'origine départage. */
    private static Comparator<ResourceLocation> relevance(String needle) {
        return Comparator.<ResourceLocation>comparingInt(id -> {
                    String path = SearchText.normalize(id.getPath().replace('_', ' '));
                    String wanted = needle.replace('_', ' ');
                    return path.equals(wanted) ? 0 : path.startsWith(wanted) ? 1 : 2;
                })
                .thenComparingInt(id -> id.getNamespace().equals("minecraft") ? 0 : 1);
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
