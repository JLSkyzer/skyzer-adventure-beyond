package fr.eriniumgroup.skyzer.warehouse.craft.smart;

import fr.eriniumgroup.skyzer.warehouse.craft.Card;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Une façon de fabriquer, lue dans les recettes du serveur. Règle pure.
 *
 * @param machine identifiant du bloc qui la fait ; vide pour la grille 3 × 3
 * @param inputs  pour la grille, exactement neuf cases, vides comprises ({@code null}) ; pour une machine, une ligne par ingrédient
 * @param outputs ce qui sort à coup sûr
 * @param lucky   ce qui sort parfois
 */
public record Way<K>(String machine, List<Need<K>> inputs, List<Card.Part<K>> outputs, List<Luck<K>> lucky) {

    /** @param odds chances d'un tour de donner cet objet, entre 0 et 1 */
    public record Luck<K>(K key, long count, double odds) {}

    /**
     * @param any  objets acceptés, n'importe lequel
     * @param kept rendu tel quel par la grille : il en faut une fois, pas à chaque tour
     */
    public record Need<K>(List<K> any, long count, boolean kept) {
        public Need {
            any = List.copyOf(any);
        }

        public Need(List<K> any, long count) {
            this(any, count, false);
        }
    }

    public Way {
        inputs = Collections.unmodifiableList(new ArrayList<>(inputs));
        outputs = List.copyOf(outputs);
        lucky = List.copyOf(lucky);
    }

    public Way(String machine, List<Need<K>> inputs, List<Card.Part<K>> outputs) {
        this(machine, inputs, outputs, List.of());
    }

    public List<Need<K>> needs() {
        return inputs.stream().filter(Objects::nonNull).toList();
    }

    /** Ce qu'un tour donne à coup sûr. */
    public long gives(K key) {
        return outputs.stream().filter(p -> p.key().equals(key)).mapToLong(Card.Part::count).sum();
    }

    private Luck<K> luck(K key) {
        return gives(key) > 0 ? null : lucky.stream().filter(l -> l.key().equals(key)).max(java.util.Comparator.comparingDouble(l -> l.count() * l.odds())).orElse(null);
    }

    /** Ce que donne un tour réussi ; 0 si cette façon ne fait jamais cet objet. */
    public long each(K key) {
        Luck<K> l = luck(key);
        return l == null ? gives(key) : l.count();
    }

    /** Chances d'un tour de donner cet objet ; 1 à coup sûr. */
    public double odds(K key) {
        Luck<K> l = luck(key);
        return l == null ? 1 : l.odds();
    }

    /** Ces ingrédients, en ces quantités, sont-ils exactement ceux de cette façon ? */
    public boolean takes(java.util.Map<K, Long> in) {
        List<Need<K>> all = needs();
        return all.size() == in.size() && all.stream().allMatch(n -> n.any().stream().anyMatch(k -> in.getOrDefault(k, 0L) == n.count()))
                && in.keySet().stream().allMatch(k -> all.stream().anyMatch(n -> n.any().contains(k)));
    }

    /** La carte exacte, une fois chaque ingrédient choisi ; {@code goal} devient son résultat voulu. */
    public Card<K> card(K goal, Function<Need<K>, K> choice) {
        List<Card.Part<K>> in = new ArrayList<>();
        inputs.forEach(n -> in.add(n == null ? null : new Card.Part<>(choice.apply(n), n.count())));
        List<Card.Part<K>> out = new ArrayList<>(outputs);
        if (luck(goal) != null) {
            out.add(new Card.Part<>(goal, each(goal)));
        }
        out.sort((a, b) -> Boolean.compare(b.key().equals(goal), a.key().equals(goal)));
        return new Card<>(machine, in, out, odds(goal));
    }
}
