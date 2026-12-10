package fr.eriniumgroup.skyzer.contracts.gen;

import java.util.Set;

/** Objet vu par le générateur : nom (clé de traduction), tags et rareté en minuscules. */
public record ItemInfo(String name, Set<String> tags, String rarity) {

    public ItemInfo(String name, Set<String> tags) {
        this(name, tags, "common");
    }
}
