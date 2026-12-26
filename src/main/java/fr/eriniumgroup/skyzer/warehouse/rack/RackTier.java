package fr.eriniumgroup.skyzer.warehouse.rack;

import java.util.Locale;

/** Paliers d'un rack (S4.2) : piles par case. Au-dessus de l'émeraude, chaque palier double le précédent. */
public enum RackTier {
    BASE(8), COPPER(16), IRON(24), GOLD(32), DIAMOND(48), NETHERITE(64), EMERALD(96),
    SEVE(192), ENGRENAGE(384), ETOILES(768), FUSION(1536);

    private final int stacks;

    RackTier(int stacks) {
        this.stacks = stacks;
    }

    /** Piles par case. */
    public int stacks() {
        return stacks;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
