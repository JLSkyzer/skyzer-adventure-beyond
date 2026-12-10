package fr.eriniumgroup.skyzer.messenger.auto;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Décisions des terminaux automatiques (pures, sans type de jeu). */
public final class AutoLogic {

    /** Un lot disponible : {@code key} identifie l'objet (id + NBT), {@code slot} sa case. */
    public record Stock(String key, int slot, int count, int maxStack) {}

    private AutoLogic() {}

    /** Mode « à événement » : chaque déclenchement est mis en file et ne se perd pas. */
    public static boolean isDiscrete(AutoTriggerMode m) {
        return m == AutoTriggerMode.REDSTONE_RISING || m == AutoTriggerMode.COMPUTER;
    }

    public static boolean risingEdge(boolean poweredNow, boolean poweredBefore) {
        return poweredNow && !poweredBefore;
    }

    public static int enqueue(int pending, int max) {
        return max <= 0 ? 0 : Math.min(pending + 1, max);
    }

    public static boolean shouldOrder(AutoTriggerMode m, boolean poweredNow, boolean poweredBefore, long storedCount,
                                      int threshold, boolean messengerFree) {
        if (!messengerFree) {
            return false;
        }
        return switch (m) {
            case REDSTONE_RISING -> risingEdge(poweredNow, poweredBefore);
            case REDSTONE_LEVEL -> poweredNow;
            case STORAGE_THRESHOLD -> storedCount < threshold;
            case COMPUTER -> false;
        };
    }

    /**
     * Ce qui part en un voyage. Chaque objet occupe des piles entières de la soute ({@code capacityItems / 64} piles) ;
     * au seuil par objet, seul le premier objet qui atteint le seuil part. Liste vide : rien ne part.
     */
    public static List<Stock> pickShipment(ShippingMode m, int threshold, List<Stock> sellable, int capacityItems) {
        Map<String, Long> totals = new LinkedHashMap<>();
        long total = 0;
        for (Stock s : sellable) {
            totals.merge(s.key(), (long) s.count(), Long::sum);
            total += s.count();
        }
        String only = null;
        if (m == ShippingMode.ITEM_THRESHOLD) {
            only = totals.entrySet().stream().filter(e -> e.getValue() >= threshold).map(Map.Entry::getKey)
                    .findFirst().orElse(null);
            if (only == null) {
                return List.of();
            }
        } else if (m == ShippingMode.TOTAL_THRESHOLD && total < threshold) {
            return List.of();
        }
        int stacks = Math.max(1, capacityItems / 64);
        Map<String, Integer> taken = new LinkedHashMap<>();
        List<Stock> out = new ArrayList<>();
        for (Stock s : sellable) {
            if (s.count() <= 0 || (only != null && !only.equals(s.key()))) {
                continue;
            }
            int max = Math.max(1, s.maxStack());
            int have = taken.getOrDefault(s.key(), 0);
            int open = (have + max - 1) / max * max - have; // place restante dans la pile entamée
            long room = open + (long) stacks * max;
            int n = (int) Math.min(s.count(), room);
            if (n <= 0) {
                continue;
            }
            stacks -= (Math.max(0, n - open) + max - 1) / max;
            taken.put(s.key(), have + n);
            out.add(new Stock(s.key(), s.slot(), n, s.maxStack()));
        }
        return out;
    }
}
