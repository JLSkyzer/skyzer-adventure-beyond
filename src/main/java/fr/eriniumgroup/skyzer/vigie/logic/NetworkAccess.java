package fr.eriniumgroup.skyzer.vigie.logic;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiPredicate;

/**
 * Une Vigie peut-elle lire ce réseau ? AE2 n'a pas de propriétaire de réseau : chaque nœud retient seulement qui l'a
 * posé. L'autorité du réseau est donc l'ensemble des poseurs de ses contrôleurs, ou, sans contrôleur, de tous ses nœuds
 * (les Vigies exceptées). Tous doivent être le propriétaire de la Vigie ou un coéquipier ; sans propriétaire connu, refus.
 */
public final class NetworkAccess {

    private NetworkAccess() {}

    /**
     * @param watcher          propriétaire de la Vigie, ou {@code null}
     * @param controllerOwners poseurs des blocs contrôleurs ({@code null} = inconnu)
     * @param nodeOwners       poseurs de tous les nœuds hors Vigies ({@code null} = inconnu)
     * @param sameTeam         vrai si les deux joueurs partagent (soi-même compris)
     */
    public static boolean allowed(UUID watcher, Collection<UUID> controllerOwners, Collection<UUID> nodeOwners,
                                  BiPredicate<UUID, UUID> sameTeam) {
        if (watcher == null) {
            return false;
        }
        List<UUID> authority = controllerOwners.stream().filter(Objects::nonNull).distinct().toList();
        if (authority.isEmpty()) {
            authority = nodeOwners.stream().filter(Objects::nonNull).distinct().toList();
        }
        return !authority.isEmpty() && authority.stream().allMatch(o -> o.equals(watcher) || sameTeam.test(watcher, o));
    }
}
