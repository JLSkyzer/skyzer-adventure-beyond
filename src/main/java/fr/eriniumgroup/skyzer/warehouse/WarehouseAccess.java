package fr.eriniumgroup.skyzer.warehouse;

import net.minecraft.server.MinecraftServer;
import java.util.List;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.crew.CrewIndex;
import fr.eriniumgroup.skyzer.domain.Domain;
import fr.eriniumgroup.skyzer.domain.DomainAccess;
import fr.eriniumgroup.skyzer.protection.guard.DomainBypass;
import fr.eriniumgroup.skyzer.domain.DomainIndex;
import fr.eriniumgroup.skyzer.domain.DomainOwner;
import fr.eriniumgroup.skyzer.domain.Plot;
import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Qui fait quoi dans un Entrepôt (S11). Il est à l'occupant de la Parcelle, sinon au Domaine, sinon au poseur. Dans un Équipage,
 * le rang décide ; un propriétaire seul tient une liste blanche.
 */
public final class WarehouseAccess {

    private WarehouseAccess() {}

    public static boolean may(ServerPlayer p, OwnedBlockEntity be, WarehouseRight right) {
        return be.getLevel() != null && may(p, be.getLevel(), be.getBlockPos(), be.owner(), right);
    }

    /** Même question, avec un message pour lui si c'est non. */
    public static boolean check(ServerPlayer p, OwnedBlockEntity be, WarehouseRight right) {
        if (may(p, be, right)) {
            return true;
        }
        refuse(p, right);
        return false;
    }

    /** Un Entrepôt endormi suit la même règle : rien n'est chargé, le lieu et le propriétaire suffisent. */
    static boolean may(ServerPlayer p, Level level, BlockPos pos, @Nullable UUID placer, WarehouseRight right) {
        if (!Guard.realPlayer(p)) {
            return false;
        }
        Domain d = DomainIndex.at(level.dimension(), pos);
        if (d == null ? Perms.isStaff(p) : DomainBypass.active(p)) {
            return true;
        }
        if (d != null && !DomainAccess.unlocked(d, p.getUUID(), pos)) {
            return false;
        }
        DomainOwner owner = owner(d, pos, placer);
        return owner == null || (owner.crew() ? owner.id().equals(CrewIndex.crewOf(p.getUUID())) && byRank(p, right) : byPlayer(p, owner.id(), right));
    }

    /** « Voir » est compris dans les autres : sans page ouverte, aucun ne sert. */
    private static boolean byRank(ServerPlayer p, WarehouseRight right) {
        return CrewIndex.can(p.getUUID(), right.rank()) || right == WarehouseRight.SEE && java.util.Arrays.stream(WarehouseRight.values()).anyMatch(r -> CrewIndex.can(p.getUUID(), r.rank()));
    }

    private static boolean byPlayer(ServerPlayer p, UUID owner, WarehouseRight right) {
        if (owner.equals(p.getUUID())) {
            return true;
        }
        if (CrewIndex.crewOf(owner) != null) { // sa liste blanche dort tant qu'il a un Équipage
            return CrewIndex.sameCrew(owner, p.getUUID()) && byRank(p, right);
        }
        Guest g = WarehouseService.get(p.server).guest(owner, p.getUUID());
        return g != null && g.has(right);
    }

    /**
     * Ces deux joueurs partagent-ils leurs blocs en terrain libre ? Même Équipage, ou chacun a donné à l'autre le droit de régler :
     * d'un seul côté, un inconnu n'aurait qu'à vous inviter pour ouvrir vos racks.
     */
    public static boolean linked(MinecraftServer server, UUID a, UUID b) {
        return a.equals(b) || CrewIndex.sameCrew(a, b) || CrewIndex.crewOf(a) == null && CrewIndex.crewOf(b) == null && trusts(server, a, b) && trusts(server, b, a);
    }

    private static boolean trusts(MinecraftServer server, UUID owner, UUID other) {
        Guest g = WarehouseService.get(server).guest(owner, other);
        return g != null && g.has(WarehouseRight.MANAGE);
    }

    /** À qui est ce qui se trouve là ; {@code null} : à personne. */
    @Nullable
    private static DomainOwner owner(@Nullable Domain d, BlockPos pos, @Nullable UUID placer) {
        Plot plot = d == null ? null : d.tenancy(pos);
        if (plot != null && plot.holder() != null) {
            return DomainOwner.player(plot.holder());
        }
        return d != null ? d.owner() : placer == null ? null : DomainOwner.player(placer);
    }

    @Nullable
    public static DomainOwner owner(OwnedBlockEntity be) {
        return owner(DomainIndex.at(be.getLevel().dimension(), be.getBlockPos()), be.getBlockPos(), be.owner());
    }

    /** Joueurs connectés qui gèrent ce qui se trouve là : eux seuls sont prévenus. */
    static List<ServerPlayer> keepers(MinecraftServer server, OwnedBlockEntity be) {
        DomainOwner o = owner(be);
        return o == null ? List.of() : server.getPlayerList().getPlayers().stream().filter(Guard::realPlayer)
                .filter(p -> o.crew() ? o.id().equals(CrewIndex.crewOf(p.getUUID())) && byRank(p, WarehouseRight.MANAGE) : byPlayer(p, o.id(), WarehouseRight.MANAGE)).toList();
    }

    /** Refus : un message et un son, pour lui seul. */
    public static void refuse(ServerPlayer p, String key) {
        p.displayClientMessage(Texts.tr(key), true);
        p.playNotifySound(WarehouseSounds.DENIED.get(), SoundSource.BLOCKS, 1F, 1F);
    }

    public static void refuse(ServerPlayer p, WarehouseRight right) {
        refuse(p, "warehouse.denied." + right.id());
    }
}
