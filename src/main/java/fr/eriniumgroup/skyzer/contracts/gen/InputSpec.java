package fr.eriniumgroup.skyzer.contracts.gen;

import java.util.Set;

/** Une entrée de recette. Les entrées non-objet (fluide, gaz) comptent comme satisfaites. */
public sealed interface InputSpec {

    /** Alternatives d'objets ; vide : recette cassée. */
    record Items(Set<String> ids) implements InputSpec {}

    record ItemTag(String tag) implements InputSpec {}

    record FluidTag(String tag) implements InputSpec {}

    record NonItem(String description) implements InputSpec {}
}
