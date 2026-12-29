package fr.eriniumgroup.skyzer.warehouse.craft;

import java.util.LinkedHashMap;
import java.util.Map;

/** Combien de tours donner à chaque poste, et ce qui manque pour une commande. Règles pures. */
public final class Lots {

    /** Ticks de travail en dessous desquels un second poste coûte plus de trajet qu'il ne fait gagner. */
    private static final int TRIP = 300;
    /** Tours en dessous desquels un lot est petit, quand on ne sait pas encore à quelle vitesse va le poste. */
    private static final int BATCH = 16;

    private Lots() {}

    /**
     * Tours à confier au prochain poste libre : une part égale, pour que des machines identiques finissent ensemble.
     *
     * @param left  tours encore à lancer
     * @param free  postes libres, celui-ci compris
     * @param holds tours que ce poste peut recevoir d'un coup
     */
    public static long share(long left, int free, long holds) {
        return share(left, free, holds, 0);
    }

    /**
     * La même chose, sans couper un petit travail en miettes : chaque poste de plus coûte une livraison et une récolte.
     *
     * @param pace ticks par tour de ce poste ; 0 si on ne le sait pas encore
     */
    public static long share(long left, int free, long holds, double pace) {
        long worth = pace <= 0 ? 1 : (long) (TRIP / pace);
        return left <= 0 || free <= 0 || holds <= 0 ? 0 : Math.min(holds, Math.max((left - 1) / free + 1, Math.min(left, worth)));
    }

    /** Un lot trop petit pour valoir à lui seul une livraison et une récolte. */
    public static boolean crumb(long runs, double pace) {
        return pace <= 0 ? runs < BATCH : runs * pace < TRIP;
    }

    /** Tours que ce stock permet. */
    public static <K> long possible(Map<K, Long> stock, Map<K, Long> needs) {
        return needs.entrySet().stream().mapToLong(e -> Math.max(0, stock.getOrDefault(e.getKey(), 0L)) / e.getValue()).min().orElse(0);
    }

    /** Tours que ce stock permet avec cette carte, ustensiles compris. */
    public static <K> long possible(Map<K, Long> stock, Card<K> card) {
        Map<K, Long> once = card.kept();
        if (once.entrySet().stream().anyMatch(e -> stock.getOrDefault(e.getKey(), 0L) < e.getValue())) {
            return 0;
        }
        Map<K, Long> uses = card.uses(), left = new LinkedHashMap<>();
        uses.keySet().forEach(k -> left.put(k, stock.getOrDefault(k, 0L) - once.getOrDefault(k, 0L)));
        return uses.isEmpty() ? Cards.MAX_COUNT : possible(left, uses);
    }

    /** Ce qui manque pour faire autant de tours. */
    public static <K> Map<K, Long> missing(Map<K, Long> stock, Map<K, Long> needs, long runs) {
        Map<K, Long> out = new LinkedHashMap<>();
        needs.forEach((k, n) -> {
            long lack = n * runs - Math.max(0, stock.getOrDefault(k, 0L));
            if (lack > 0) {
                out.put(k, lack);
            }
        });
        return out;
    }

    /**
     * Tours encore à lancer. Rien n'est compté deux fois : les résultats pris se lisent dans le registre, les autres se relisent
     * dans les postes et les tournées, donc une coupure ne peut pas les fausser.
     *
     * @param wanted résultats demandés
     * @param made   résultats déjà pris par un robot
     * @param held   résultats faits ou à venir dans les postes et les tournées en route vers eux
     * @param each   résultats par tour
     */
    public static long left(long wanted, long made, long held, long each) {
        return (Math.max(0, wanted - made - held) + each - 1) / each;
    }

    /**
     * Tours dont les ingrédients tiennent dans ce nombre de cases.
     *
     * @param stack taille d'une pile de chaque objet
     */
    public static <K> long holds(Map<K, Long> needs, java.util.function.ToIntFunction<K> stack, int slots) {
        return holds((long n) -> {
            Map<K, Long> all = new LinkedHashMap<>();
            needs.forEach((k, x) -> all.put(k, x * n));
            return all;
        }, stack, slots);
    }

    /** @param needs objets en tout pour ce nombre de tours */
    public static <K> long holds(java.util.function.LongFunction<Map<K, Long>> needs, java.util.function.ToIntFunction<K> stack, int slots) {
        long lo = 0, hi = slots * 64L;
        while (lo < hi) {
            long mid = (lo + hi + 1) / 2;
            long used = needs.apply(mid).entrySet().stream().mapToLong(e -> (e.getValue() - 1) / stack.applyAsInt(e.getKey()) + 1).sum();
            if (used <= slots) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return lo;
    }
}
