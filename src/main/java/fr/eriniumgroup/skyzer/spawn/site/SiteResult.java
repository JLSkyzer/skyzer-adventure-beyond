package fr.eriniumgroup.skyzer.spawn.site;

/** Emplacement retenu ; {@code valid} faux : meilleur candidat de repli, avec la raison. */
public record SiteResult(int x, int z, int baseY, int relief, boolean valid, boolean water, String reason) {}
