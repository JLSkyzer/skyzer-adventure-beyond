package fr.eriniumgroup.skyzer.contracts;

public enum RerollResult {
    OK_FREE, OK_PAID, COMPLETED, STARTED, UNKNOWN, INSUFFICIENT_FUNDS, NO_ALTERNATIVE;

    public boolean ok() {
        return this == OK_FREE || this == OK_PAID;
    }
}
