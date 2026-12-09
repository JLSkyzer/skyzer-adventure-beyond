package fr.eriniumgroup.skyzer.messenger.flight;

/** Point d'un vol : dimension (id de registre en texte) et coordonnées. Aucun type Minecraft : testable en JUnit. */
public record Waypoint(String dim, double x, double y, double z) {}
