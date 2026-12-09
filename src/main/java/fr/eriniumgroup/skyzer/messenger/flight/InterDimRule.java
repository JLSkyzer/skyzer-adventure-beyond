package fr.eriniumgroup.skyzer.messenger.flight;

/** Supplément d'un trajet entre deux dimensions : ticks en plus et centimes en plus. */
public record InterDimRule(long extraTicks, long extraCents) {}
