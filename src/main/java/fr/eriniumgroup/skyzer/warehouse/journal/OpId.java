package fr.eriniumgroup.skyzer.warehouse.journal;

/** Numéro d'une opération : la session du serveur qui l'a créée, puis son rang dans cette session. */
public record OpId(long session, long seq) {}
