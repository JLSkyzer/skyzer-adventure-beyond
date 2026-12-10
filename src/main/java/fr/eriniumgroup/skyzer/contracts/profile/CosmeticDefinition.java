package fr.eriniumgroup.skyzer.contracts.profile;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;

import javax.annotation.Nullable;

/** Un cosmétique de {@code cosmetics/cosmetics.json} : particules autour du joueur ou cadre d'avatar. */
public record CosmeticDefinition(String id, Kind kind, @Nullable String particle, int count, @Nullable String css,
                                 LocalizedText name) {

    public enum Kind {
        PARTICLE, FRAME
    }
}
