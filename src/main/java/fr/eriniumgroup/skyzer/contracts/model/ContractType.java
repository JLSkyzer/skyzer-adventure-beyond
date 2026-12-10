package fr.eriniumgroup.skyzer.contracts.model;

import java.util.Locale;
import java.util.Optional;

public enum ContractType {
    HARVEST, DELIVERY, HUNT, EXPLORE;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<ContractType> byId(String id) {
        for (ContractType t : values()) {
            if (t.id().equals(id)) {
                return Optional.of(t);
            }
        }
        return Optional.empty();
    }
}
