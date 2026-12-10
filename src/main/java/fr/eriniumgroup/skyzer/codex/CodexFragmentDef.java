package fr.eriniumgroup.skyzer.codex;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;

/** Un fragment (ou une page de lore) : un titre et un texte. */
public record CodexFragmentDef(LocalizedText title, LocalizedText text) {
}
