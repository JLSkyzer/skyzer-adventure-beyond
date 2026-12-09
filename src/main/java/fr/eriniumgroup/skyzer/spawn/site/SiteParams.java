package fr.eriniumgroup.skyzer.spawn.site;

/** Paramètres de la recherche d'emplacement du spawn. */
public record SiteParams(int centerX, int centerZ, int radius, int step, int footprintHalf, int ringWidth, int zoneMargin,
                         int maxRelief, int seaLevel, int sampleStep) {

    public static SiteParams defaults(int seaLevel) {
        return new SiteParams(0, 0, 512, 16, 66, 24, 32, 12, seaLevel, 4);
    }
}
