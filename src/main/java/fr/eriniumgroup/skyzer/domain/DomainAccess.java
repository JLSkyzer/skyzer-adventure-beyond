package fr.eriniumgroup.skyzer.domain;

import fr.eriniumgroup.skyzer.crew.CrewIndex;
import fr.eriniumgroup.skyzer.crew.CrewRank;
import fr.eriniumgroup.skyzer.crew.CrewRight;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;
import java.util.UUID;

/** Droits d'un joueur dans un Domaine, Équipages compris. Ne lit que des instantanés. */
public final class DomainAccess {

    private DomainAccess() {}

    public static Relation relation(Domain d, UUID player) {
        DomainOwner owner = d.owner();
        if (!owner.crew()) {
            return owner.id().equals(player) ? Relation.OWNER : CrewIndex.sameCrew(owner.id(), player) ? Relation.MEMBER
                    : CrewIndex.allied(player, owner.id()) ? Relation.ALLY : Relation.STRANGER;
        }
        CrewIndex.Info crew = CrewIndex.of(player);
        if (crew == null) {
            return Relation.STRANGER;
        }
        if (crew.id().equals(owner.id())) {
            return CrewIndex.rankOf(player) == CrewRank.CAPTAIN ? Relation.OWNER : Relation.MEMBER;
        }
        return crew.allies().contains(owner.id()) ? Relation.ALLY : Relation.STRANGER;
    }

    /** @param pos bloc visé, pour les verrous de conteneur ; {@code null} : l'action ne vise pas de bloc */
    public static boolean allows(Domain d, UUID player, DomainAction action, @Nullable BlockPos pos) {
        Plot plot = pos == null ? null : d.tenancy(pos);
        if (plot != null) {
            return plot.allows(player, action);
        }
        Relation relation = relation(d, player);
        if (relation == Relation.ALLY && allyDenied(d, player, action)) {
            relation = Relation.STRANGER;
        }
        // le rang ne compte que dans un Domaine d'Équipage : chez soi, on ouvre à ses coéquipiers sans distinction
        boolean rank = !d.owner().crew() || CrewIndex.can(player, action == DomainAction.BUILD ? CrewRight.BUILD : CrewRight.OPEN);
        if (!DomainRules.allows(relation, rank, d.level(action), d.granted(player, action, DomainService.now()))
                && !(action == DomainAction.INTERACT && d.tenant(player))) { // portes et boutons du chemin qui mène à sa Parcelle
            return false;
        }
        // casser un conteneur verrouillé, c'est aussi l'ouvrir
        return pos == null || action != DomainAction.CONTAINER && action != DomainAction.BUILD || unlocked(d, player, pos);
    }

    /** L'Équipage de ce lieu a retiré ce droit à cet allié-là. */
    private static boolean allyDenied(Domain d, UUID player, DomainAction action) {
        CrewIndex.Info home = d.owner().crew() ? CrewIndex.byId(d.owner().id()) : CrewIndex.of(d.owner().id());
        return home != null && home.denies(CrewIndex.crewOf(player), action);
    }

    /** Casser ce bloc : comme construire, sauf pour l'occupant qui déménage. */
    public static boolean mayBreak(Domain d, UUID player, BlockPos pos) {
        Plot plot = d.tenancy(pos);
        return plot != null ? plot.mayBreak(player) : allows(d, player, DomainAction.BUILD, pos);
    }

    /** Aucun verrou sur ce bloc, ou un verrou que ce joueur ouvre. */
    public static boolean unlocked(Domain d, UUID player, BlockPos pos) {
        Domain.Lock lock = d.lockAt(pos);
        return lock == null || relation(d, player) == Relation.OWNER || opens(lock, player);
    }

    private static boolean opens(Domain.Lock lock, UUID player) {
        if (lock.player() != null) {
            return lock.player().equals(player);
        }
        CrewRank needed = lock.rank() == null ? null : CrewRank.byId(lock.rank());
        CrewRank rank = CrewIndex.rankOf(player);
        return needed == null || rank != null && rank.compareTo(needed) >= 0;
    }

    /** Agrandir, régler, libérer. */
    public static boolean canManage(Domain d, UUID player) {
        return d.owner().crew() ? d.owner().id().equals(CrewIndex.crewOf(player)) && CrewIndex.can(player, CrewRight.DOMAIN)
                : d.owner().id().equals(player);
    }
}
