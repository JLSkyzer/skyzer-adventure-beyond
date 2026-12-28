package fr.eriniumgroup.skyzer.warehouse.panel;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.web.WebJson;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Le stock tel qu'un joueur l'a déjà sous les yeux : on ne lui envoie que ce qui change. */
public final class StockFeed {

    /**
     * Types gardés au plus, et taille d'un envoi : un grand stock part en plusieurs fois, les plus nombreux d'abord. Un objet rare arrive
     * donc un peu après, mais il arrive.
     */
    private static final int MAX_TYPES = 20_000, MAX_CHARS = 200_000, MAX_TAG = 800;

    private final Map<String, long[]> sent = new HashMap<>();

    /** Différence depuis le dernier envoi : jeton → objet, quantité et part promise ; {@code null} s'il n'y en a plus. */
    public JsonObject diff(WarehouseService service, @Nullable WarehouseNet net) {
        return net == null ? diff(Map.of(), Map.of()) : diff(net.stock(), service.promised(net));
    }

    /** Même chose pour un stock qu'on ne voit plus en direct. */
    public JsonObject diff(Map<ItemKey, Long> stock, Map<ItemKey, Long> promised) {
        JsonObject out = new JsonObject();
        Map<String, long[]> now = new LinkedHashMap<>();
        if (!stock.isEmpty()) {
            int chars = 0;
            List<Map.Entry<ItemKey, Long>> all = stock.entrySet().stream()
                    .sorted(Map.Entry.<ItemKey, Long>comparingByValue().reversed().thenComparing(e -> e.getKey().token())).limit(MAX_TYPES).toList();
            for (Map.Entry<ItemKey, Long> e : all) {
                String token = e.getKey().token();
                long[] v = {e.getValue(), promised.getOrDefault(e.getKey(), 0L)};
                long[] old = sent.get(token);
                if (old == null) {
                    JsonObject x = new JsonObject();
                    x.add("item", item(e.getKey()));
                    x.addProperty("n", v[0]);
                    x.addProperty("kept", v[1]);
                    x.addProperty("max", e.getKey().maxStack());
                    if (DropItem.is(e.getKey())) {
                        x.addProperty("mb", true);
                    }
                    chars += x.toString().length() + token.length();
                    if (chars > MAX_CHARS && out.size() > 0) {
                        continue; // au prochain envoi
                    }
                    out.add(token, x);
                } else if (old[0] != v[0] || old[1] != v[1]) {
                    JsonObject x = new JsonObject();
                    x.addProperty("n", v[0]);
                    x.addProperty("kept", v[1]);
                    out.add(token, x);
                }
                now.put(token, v);
            }
        }
        for (String gone : sent.keySet()) {
            if (!now.containsKey(gone)) {
                out.add(gone, JsonNull.INSTANCE);
            }
        }
        sent.clear();
        sent.putAll(now);
        return out;
    }

    /** Type que désigne une page, parmi ceux du stock ; {@code null} s'il n'y est plus. */
    @Nullable
    public static ItemKey find(@Nullable WarehouseNet net, String token) {
        return net == null ? null : net.stock().keySet().stream().filter(k -> k.token().equals(token)).findFirst().orElse(null);
    }

    /** Un objet aux données énormes (livre, sac) garde son nom, pas tout son contenu. */
    public static JsonObject item(ItemKey key) {
        ItemStack s = key.stack(1);
        if (s.hasTag() && s.getTag().toString().length() > MAX_TAG) {
            Component name = s.getHoverName();
            s = new ItemStack(s.getItem()).setHoverName(name);
        }
        return WebJson.item(s);
    }
}
