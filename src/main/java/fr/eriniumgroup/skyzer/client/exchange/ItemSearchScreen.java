package fr.eriniumgroup.skyzer.client.exchange;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.client.web.PageWebScreen;
import fr.eriniumgroup.skyzer.exchange.directory.DirectorySearch;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Pages {@code etals}, {@code orders} et {@code chronicles_editor} : le serveur ignore la langue du joueur, le client joint donc à la recherche les
 * objets dont le nom affiché contient le texte. Ce n'est qu'un filtre, le serveur reste maître des résultats.
 */
public final class ItemSearchScreen extends PageWebScreen {

    private static final int MAX_IDS = 128;
    private static final Map<String, String> NAMES = new LinkedHashMap<>();
    private static String language = "";

    public ItemSearchScreen(String screenId, JsonObject init, @Nullable BlockPos pos) {
        super(screenId, init, pos);
    }

    @Override
    public void onPageMessage(String action, JsonObject payload) {
        join(action.equals("search") ? "item" : action.equals("items.search") ? "query" : "text", payload);
        super.onPageMessage(action, payload);
    }

    /** Ajoute à cette recherche les objets dont le nom affiché contient le texte. */
    public static void join(String key, JsonObject payload) {
        if (payload.has(key) && payload.get(key).isJsonPrimitive()) {
            String text = DirectorySearch.normalize(payload.get(key).getAsString());
            if (!text.isEmpty()) {
                payload.add("ids", matching(text));
            }
        }
    }

    private static JsonArray matching(String text) {
        String current = Minecraft.getInstance().getLanguageManager().getSelected();
        if (!current.equals(language) || NAMES.isEmpty()) {
            language = current;
            NAMES.clear();
            ForgeRegistries.ITEMS.getEntries().forEach(e -> {
                try {
                    NAMES.put(e.getKey().location().toString(),
                            DirectorySearch.normalize(new ItemStack(e.getValue()).getHoverName().getString()));
                } catch (RuntimeException ignored) {
                    // un objet d'un autre mod sans nom calculable reste trouvable par son identifiant
                }
            });
        }
        JsonArray out = new JsonArray();
        if (text.startsWith("#")) {
            String q = text.substring(1);
            if (!q.isEmpty()) {
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getTags().filter(t -> t.getFirst().location().toString().contains(q)).flatMap(t -> t.getSecond().stream())
                        .flatMap(i -> i.unwrapKey().stream()).map(k -> k.location().toString()).distinct().limit(MAX_IDS).forEach(out::add);
            }
            return out;
        }
        for (var e : NAMES.entrySet()) {
            if (e.getValue().contains(text)) {
                out.add(e.getKey());
                if (out.size() >= MAX_IDS) {
                    break;
                }
            }
        }
        return out;
    }
}
