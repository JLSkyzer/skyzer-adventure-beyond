package fr.eriniumgroup.skyzer.protection.guard;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.domain.Domain;
import fr.eriniumgroup.skyzer.domain.DomainAccess;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.domain.DomainIndex;
import fr.eriniumgroup.skyzer.domain.DomainOwner;
import fr.eriniumgroup.skyzer.domain.Plot;
import fr.eriniumgroup.skyzer.domain.DomainRules;
import fr.eriniumgroup.skyzer.protection.zone.ZoneFlag;
import fr.eriniumgroup.skyzer.protection.zone.ZoneRules;
import fr.eriniumgroup.skyzer.protection.zone.ZoneService;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;

import javax.annotation.Nullable;

/**
 * « Cet auteur peut-il faire cela ici ? » Zone du serveur d'abord, Domaine ensuite ; dans le doute, non. Le client
 * n'est jamais interrogé : il répond toujours oui, le serveur décide.
 */
public final class TerrainGuard {

    private TerrainGuard() {}

    /** Zone du serveur, ou arène d'un Gardien : personne n'y bâtit. */
    public static boolean noBuild(Level level, BlockPos pos) {
        return ZoneService.hasFlag(level, pos, ZoneFlag.NO_BUILD) || ArenaGuard.protects(level, pos);
    }

    /** Vrai s'il n'y a rien à garder ici : ni zone {@code NO_BUILD}, ni arène, ni Domaine. */
    public static boolean free(LevelReader reader, BlockPos pos) {
        return !(reader instanceof Level level) || level.isClientSide
                || DomainIndex.at(level.dimension(), pos) == null && !noBuild(level, pos);
    }

    public static boolean allows(LevelReader reader, BlockPos pos, Actor actor, DomainAction action) {
        if (!(reader instanceof Level level) || level.isClientSide) {
            return true;
        }
        if (action == DomainAction.BUILD && noBuild(level, pos) && !zoneBypass(actor.player())) {
            return false;
        }
        Domain d = DomainIndex.at(level.dimension(), pos);
        if (d == null) {
            // Domaines perdus : personne ne construit plus, sauf le staff, le temps de les remettre
            return !DomainIndex.locked() || action != DomainAction.BUILD || actor.player() == null || Perms.isStaff(actor.player());
        }
        return allows(d, pos, actor, action);
    }

    private static boolean allows(Domain d, BlockPos pos, Actor actor, DomainAction action) {
        if (actor.player() != null && DomainBypass.active(actor.player())) {
            return true;
        }
        boolean ok = actor.id() != null ? DomainAccess.allows(d, actor.id(), action, pos) : machineAllowed(d, pos, actor, action);
        if (!ok && actor.player() == null) {
            GuardLog.refused(d, action, pos, actor.source());
        }
        return ok;
    }

    /** Dans une Parcelle prise, la machine doit être à son occupant ; en restitution, plus rien ne s'y construit. */
    private static boolean machineAllowed(Domain d, BlockPos pos, Actor actor, DomainAction action) {
        Plot plot = d.tenancy(pos);
        return plot == null || plot.holder() == null ? DomainRules.machineAllowed(actor.home(), d.owner())
                : DomainRules.machineAllowed(actor.home(), DomainOwner.player(plot.holder())) && (plot.graceEnd() == 0 || action != DomainAction.BUILD);
    }

    /** Joueur réel avec la permission de construire dans les zones du serveur. */
    private static boolean zoneBypass(@Nullable ServerPlayer p) {
        return p != null && ZoneRules.bypass(Perms.has(p, "skyzer_beyond.spawn.bypass", p.hasPermissions(2)), ZoneFlag.NO_BUILD);
    }

    /** Une machine posée en {@code from} agit en {@code to}. */
    public static boolean machine(LevelReader reader, BlockPos from, BlockPos to, DomainAction action, String source) {
        if (!(reader instanceof Level level) || level.isClientSide) {
            return true;
        }
        if (action == DomainAction.BUILD && noBuild(level, to) && !noBuild(level, from)) {
            return false;
        }
        Domain d = DomainIndex.at(level.dimension(), to);
        return d == null || !d.hasTenants() && d.contains(net.minecraft.world.level.ChunkPos.asLong(from.getX() >> 4, from.getZ() >> 4))
                || allows(d, to, Actor.machine(level, from, source), action);
    }

    /** Un engin agit en {@code to} ; {@code from} : son lieu d'assemblage s'il est dans ce monde, sinon {@code null}. */
    static boolean engine(Level level, @Nullable BlockPos from, BlockPos to, Actor actor, DomainAction action) {
        if (level.isClientSide) {
            return true;
        }
        if (action == DomainAction.BUILD && noBuild(level, to) && (from == null || !noBuild(level, from))) {
            return false;
        }
        Domain d = DomainIndex.at(level.dimension(), to);
        return d == null || allows(d, to, actor, action);
    }

    /** Machine dont l'origine est inconnue : refusée dans tout Domaine, et dans les zones du serveur pour le terrain. */
    public static boolean unknown(LevelReader reader, BlockPos to, DomainAction action, String source) {
        return allows(reader, to, Actor.unknown(source), action);
    }

    /** Un déplacement (piston, liquide, objet) de {@code from} vers {@code to} franchit-il la limite d'un Domaine étranger ? */
    public static boolean crosses(Level level, BlockPos from, BlockPos to) {
        if (level.isClientSide || !DomainIndex.tenants() && from.getX() >> 4 == to.getX() >> 4 && from.getZ() >> 4 == to.getZ() >> 4) {
            return false;
        }
        DomainOwner target = DomainIndex.ownerAt(level.dimension(), to);
        return target != null && !target.equals(DomainIndex.ownerAt(level.dimension(), from));
    }

    /** Vérifie, et prévient le joueur en cas de refus. */
    public static boolean check(Level level, BlockPos pos, @Nullable Entity by, DomainAction action) {
        Actor actor = Actor.of(by);
        if (allows(level, pos, actor, action)) {
            return true;
        }
        if (actor.player() != null) {
            deny(actor.player(), level, pos, action);
        }
        return false;
    }

    /** Casser : comme construire, sauf dans une Parcelle en fin de bail, que son occupant peut encore démonter. */
    public static boolean checkBreak(Level level, BlockPos pos, @Nullable Entity by) {
        Domain d = DomainIndex.at(level.dimension(), pos);
        Actor actor = d == null || !d.hasTenants() ? null : Actor.of(by);
        return actor != null && actor.id() != null && d.tenancy(pos) != null && DomainAccess.mayBreak(d, actor.id(), pos)
                || check(level, pos, by, DomainAction.BUILD);
    }

    public static void deny(ServerPlayer p, Level level, BlockPos pos, DomainAction action) {
        if (!Guard.realPlayer(p)) {
            return;
        }
        Domain d = DomainIndex.at(level.dimension(), pos);
        if (d == null && ArenaGuard.protects(level, pos)) {
            p.displayClientMessage(Texts.tr("zone.denied.arena"), true);
        } else if (d == null) {
            p.displayClientMessage(DomainIndex.locked() ? Texts.tr("domain.denied.data_lost") : Texts.tr("zone.denied.build"), true);
        } else if (d.tenancy(pos) != null) {
            Plot plot = d.tenancy(pos);
            boolean own = p.getUUID().equals(plot.holder());
            p.displayClientMessage(Texts.tr(own ? "domain.denied.plot_grace" : "domain.denied.plot", plot.holderName()), true);
        } else if (d.lockAt(pos) != null && DomainAccess.allows(d, p.getUUID(), action, null)) {
            p.displayClientMessage(Texts.tr("domain.denied.locked"), true);
        } else {
            p.displayClientMessage(Texts.tr("domain.denied." + action.id(), d.ownerName()), true);
        }
    }
}
