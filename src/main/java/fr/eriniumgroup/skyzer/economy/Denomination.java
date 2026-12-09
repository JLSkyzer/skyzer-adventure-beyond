package fr.eriniumgroup.skyzer.economy;

/** Les 9 coupures, dans l'ordre croissant (aligné sur {@link EconomyConfig#values()}). */
public enum Denomination {
    COIN_10C("coin_10c"), COIN_50C("coin_50c"), COIN_1("coin_1"), COIN_5("coin_5"), COIN_10("coin_10"), COIN_50("coin_50"),
    BILL_100("bill_100"), BILL_500("bill_500"), BILL_1000("bill_1000");

    private final String id;

    Denomination(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public boolean isBill() {
        return name().startsWith("BILL");
    }

    public long value() {
        return EconomyConfig.values()[ordinal()];
    }
}
