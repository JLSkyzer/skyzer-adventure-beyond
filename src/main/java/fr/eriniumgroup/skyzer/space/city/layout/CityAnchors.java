package fr.eriniumgroup.skyzer.space.city.layout;

/** Les cinq îles fixes. */
public enum CityAnchors {
    PALACE(0, 0, 64),
    MARKET(0, -384, 48),
    WORKSHOP(384, 0, 48),
    OBSERVATORY(0, 384, 48),
    GARDENS(-384, 0, 48);

    /** Dessus plat de toutes les ancres. */
    public static final int TOP_Y = 100;

    private final int x;
    private final int z;
    private final int radius;

    CityAnchors(int x, int z, int radius) {
        this.x = x;
        this.z = z;
        this.radius = radius;
    }

    public int x() {
        return x;
    }

    public int z() {
        return z;
    }

    public int radius() {
        return radius;
    }

    public Island island() {
        return new Island(x, TOP_Y, z, radius, true);
    }
}
