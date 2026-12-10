package fr.eriniumgroup.skyzer.space.city.quarter;

import fr.eriniumgroup.skyzer.space.city.layout.CityAnchors;
import net.minecraft.util.StringRepresentable;

import javax.annotation.Nullable;
import java.util.Locale;

/** Les cinq quartiers à rallumer. */
public enum Quarter implements StringRepresentable {
    MARKET(CityAnchors.MARKET),
    WORKSHOP(CityAnchors.WORKSHOP),
    OBSERVATORY(CityAnchors.OBSERVATORY),
    GARDENS(CityAnchors.GARDENS),
    PALACE(CityAnchors.PALACE);

    private final CityAnchors anchor;

    Quarter(CityAnchors anchor) {
        this.anchor = anchor;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    @Override
    public String getSerializedName() {
        return id();
    }

    public CityAnchors anchor() {
        return anchor;
    }

    /** Nom du fichier de structure sous {@code city/}. */
    public String schem() {
        return "city/" + id();
    }

    @Nullable
    public static Quarter byId(String id) {
        for (Quarter q : values()) {
            if (q.id().equals(id)) {
                return q;
            }
        }
        return null;
    }
}
