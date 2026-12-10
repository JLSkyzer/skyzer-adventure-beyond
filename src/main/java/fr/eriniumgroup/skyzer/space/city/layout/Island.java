package fr.eriniumgroup.skyzer.space.city.layout;

/** Une île : centre, hauteur du sommet, rayon ; les ancres (Palais et quartiers) sont plates. */
public record Island(int cx, int cy, int cz, int radius, boolean anchor) {}
