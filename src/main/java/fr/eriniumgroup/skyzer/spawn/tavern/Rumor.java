package fr.eriniumgroup.skyzer.spawn.tavern;

import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Une rumeur : texte vague (secteur + distance arrondie à 250 blocs), et, si la source en fournit, un indice précis payant
 * (direction à 15° près, distance à 50 blocs près). Jamais de coordonnées. {@code byLang} : texte par langue des rumeurs de lore
 * (vide pour les autres sources). {@code place} : le lieu dont elle parle (vide sinon) ; d'une même source, chaque joueur
 * ne lit que le premier lieu qu'il ne connaît pas.
 */
public record Rumor(String sourceId, Component vague, @Nullable Component precise, long preciseCostCents, Map<String, String> byLang,
                    String place) {

    public Rumor(String sourceId, Component vague, @Nullable Component precise, long preciseCostCents, Map<String, String> byLang) {
        this(sourceId, vague, precise, preciseCostCents, byLang, "");
    }

    public Rumor(String sourceId, Component vague, @Nullable Component precise, long preciseCostCents, String place) {
        this(sourceId, vague, precise, preciseCostCents, Map.of(), place);
    }

    public Rumor(String sourceId, Component vague, @Nullable Component precise, long preciseCostCents) {
        this(sourceId, vague, precise, preciseCostCents, Map.of());
    }

    public Rumor {
        byLang = Map.copyOf(byLang);
    }
}
