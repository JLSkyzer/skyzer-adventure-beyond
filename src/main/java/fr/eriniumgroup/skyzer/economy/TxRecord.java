package fr.eriniumgroup.skyzer.economy;

/** Entrée d'historique : {@code delta} signé du point de vue du compte. */
public record TxRecord(long time, TxType type, long delta, long balanceAfter, String counterpart, String ref) {}
