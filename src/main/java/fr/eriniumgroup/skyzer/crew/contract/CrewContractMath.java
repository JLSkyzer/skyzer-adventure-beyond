package fr.eriniumgroup.skyzer.crew.contract;

/** Barème du Contrat d'Équipage. */
public final class CrewContractMath {

    /** Au-delà, un grand Équipage n'allonge plus le Contrat. */
    public static final int MAX_COUNTED = 12;

    private CrewContractMath() {}

    /** Un seul membre actif : 1 ; chacun des suivants ajoute {@code perMember}. */
    public static double factor(int active, double perMember) {
        return 1 + Math.max(0, Math.min(active, MAX_COUNTED) - 1) * perMember;
    }

    public static long scale(long base, double factor) {
        return Math.max(1, Math.round(base * factor));
    }

    /** Apport minimal pour toucher la réputation : au moins une unité, jamais zéro. */
    public static long minimum(long required, double minShare) {
        return Math.max(1, (long) Math.ceil(required * minShare));
    }
}
