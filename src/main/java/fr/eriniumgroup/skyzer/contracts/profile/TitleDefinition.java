package fr.eriniumgroup.skyzer.contracts.profile;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;

/** Un titre de {@code titles/titles.json} ; {@code color} est une couleur {@code #RRGGBB}. */
public record TitleDefinition(String id, LocalizedText text, String color) {}
