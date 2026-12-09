package fr.eriniumgroup.skyzer.messenger.flight;

/** Étape d'un voyage : en file, en vol (aller, retour) ou déposé et en attente d'un tampon chargé. */
public enum FlightPhase { QUEUED, OUTBOUND, RETURN, AWAITING_PICKUP }
