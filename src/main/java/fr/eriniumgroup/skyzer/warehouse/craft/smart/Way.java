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
 * @param outputs ce qui sort à coup sûr ; un résultat au hasard n'y est pas
 */
public record Way<K>(String machine, List<Need<K>> inputs, List<Card.Part<K>> outputs) {

    /** @param any objets acceptés, n'importe lequel */
    public record Need<K>(List<K> any, long count) {
        public Need {
            any = List.copyOf(any);
        }
    }

    public Way {
        inputs = Collections.unmodifiableList(new ArrayList<>(inputs));
        outputs = List.copyOf(outputs);
    }

    public List<Need<K>> needs() {
        return inputs.stream().filter(Objects::nonNull).toList();
    }

    public long gives(K key) {
        return outputs.stream().filter(p -> p.key().equals(key)).mapToLong(Card.Part::count).sum();
    }

    /** La carte exacte, une fois chaque ingrédient choisi ; {@code goal} devient son résultat voulu. */
    public Card<K> card(K goal, Function<Need<K>, K> choice) {
        List<Card.Part<K>> in = new ArrayList<>();
        inputs.forEach(n -> in.add(n == null ? null : new Card.Part<>(choice.apply(n), n.count())));
        List<Card.Part<K>> out = new ArrayList<>(outputs);
        out.sort((a, b) -> Boolean.compare(b.key().equals(goal), a.key().equals(goal)));
        return new Card<>(machine, in, out);
    }
}
