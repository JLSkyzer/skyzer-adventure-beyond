package fr.eriniumgroup.skyzer.crew;

import fr.eriniumgroup.api.PermissionKey;
import fr.eriniumgroup.api.PermissionKeys;
import fr.eriniumgroup.api.RankAPI;

import java.util.UUID;

/** Permissions des Équipages déclarées à Erinium Rank. */
public final class CrewPermissions {

    /** 0 : la limite de la configuration. */
    public static final PermissionKey<Integer> MAX_MEMBERS = PermissionKeys.register(PermissionKey.integer(
            "skyzer_beyond.crew.max_members", 0, "Taille maximale de l'Équipage de ce joueur (0 : configuration)"));

    private CrewPermissions() {}

    /** Charge la classe : les clés s'enregistrent. */
    public static void init() {}

    /**
     * La meilleure limite des membres, connectés ou non : Erinium lit les rangs hors ligne, la règle ne bouge donc pas
     * quand un membre se déconnecte.
     */
    public static int maxMembers(Crew crew) {
        int max = CrewConfig.maxMembers();
        for (CrewMember m : crew.members()) {
            max = Math.max(max, of(m.id()));
        }
        return max;
    }

    private static int of(UUID player) {
        Integer v = RankAPI.get(player, MAX_MEMBERS);
        return v == null ? 0 : v;
    }
}
