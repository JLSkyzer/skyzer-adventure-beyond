package fr.eriniumgroup.skyzer.spawn.tavern;

/** Mise en forme des rumeurs : jamais de coordonnées, seulement un secteur et une distance arrondie. */
public final class RumorText {

    private static final String[] SECTORS = {"east", "south_east", "south", "south_west", "west", "north_west", "north", "north_east"};

    private RumorText() {}

    /** Secteur cardinal (8) de la direction (dx, dz) ; l'axe z croît vers le sud. */
    public static String sector(int dx, int dz) {
        double angle = Math.toDegrees(Math.atan2(dz, dx)); // 0 = est, 90 = sud
        int i = (int) Math.round(((angle % 360) + 360) % 360 / 45.0) % 8;
        return SECTORS[i];
    }

    /** Arrondi au multiple de {@code step} le plus proche (au-dessus en cas d'égalité). */
    public static int roundTo(int distance, int step) {
        return Math.floorDiv(distance + step / 2, step) * step;
    }

    /** Direction en degrés (0 = nord, sens horaire), arrondie à {@code step} degrés. */
    public static int bearing(int dx, int dz, int step) {
        double deg = Math.toDegrees(Math.atan2(dx, -dz));
        int r = roundTo((int) Math.round(((deg % 360) + 360) % 360), step);
        return r % 360;
    }
}
