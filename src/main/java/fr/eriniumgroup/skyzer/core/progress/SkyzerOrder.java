package fr.eriniumgroup.skyzer.core.progress;

import java.util.Locale;
import java.util.Optional;

/** Les trois Ordres de Skyzer. */
public enum SkyzerOrder {
    SEVE, ENGRENAGE, ETOILES;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<SkyzerOrder> byId(String id) {
        for (SkyzerOrder o : values()) {
            if (o.id().equals(id)) {
                return Optional.of(o);
            }
        }
        return Optional.empty();
    }
}
