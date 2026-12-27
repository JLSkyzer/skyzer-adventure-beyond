package fr.eriniumgroup.skyzer.warehouse.rack;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** Paliers d'un rack (S4.2) : piles par case. Au-dessus de l'émeraude, chaque palier double le précédent. */
public enum RackTier implements StringRepresentable {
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

    /** Palier juste en dessous : celui qu'un kit améliore. Le rack normal n'en a pas d'autre que lui-même. */
    public RackTier below() {
        return values()[Math.max(0, ordinal() - 1)];
    }

    @Override
    public String getSerializedName() {
        return id();
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
