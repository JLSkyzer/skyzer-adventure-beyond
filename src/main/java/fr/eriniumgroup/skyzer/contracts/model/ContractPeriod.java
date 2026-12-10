package fr.eriniumgroup.skyzer.contracts.model;

import java.util.Locale;

public enum ContractPeriod {
    DAILY, WEEKLY;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
