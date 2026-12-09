package fr.eriniumgroup.skyzer.shop;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Paniers en mémoire (non persistés), un par joueur. Le panier n'est qu'une liste d'intentions, rien n'y est de confiance. */
public final class ShopCarts {

    private static final Map<UUID, Map<String, Integer>> CARTS = new LinkedHashMap<>();

    private ShopCarts() {}

    public static synchronized List<CartLine> get(UUID player) {
        List<CartLine> out = new ArrayList<>();
        CARTS.getOrDefault(player, Map.of()).forEach((id, n) -> out.add(new CartLine(id, n)));
        return out;
    }

    /** {@code count ≤ 0} retire la ligne. */
    public static synchronized void set(UUID player, String articleId, int count) {
        if (count <= 0) {
            Map<String, Integer> m = CARTS.get(player);
            if (m != null) {
                m.remove(articleId);
                if (m.isEmpty()) {
                    CARTS.remove(player);
                }
            }
            return;
        }
        CARTS.computeIfAbsent(player, k -> new LinkedHashMap<>()).put(articleId, count);
    }

    public static synchronized void clear(UUID player) {
        CARTS.remove(player);
    }
}
