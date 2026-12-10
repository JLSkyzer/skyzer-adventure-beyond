package fr.eriniumgroup.skyzer.chronicles.book;

/** Un onglet du livre : identifiant (libellé {@code skyzer_beyond.book.tab.<id>}), écran web, rang. */
public record BookTab(String id, String screen, int order) {
}
