package fr.eriniumgroup.skyzer.crew;

import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.essentials.player.PlayerRecords;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;

import javax.annotation.Nullable;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Tout ce qui modifie un Équipage passe ici, sur le fil serveur, droits vérifiés à chaque demande : l'écran et les
 * commandes ne décident de rien. Chaque opération est entière ou n'a pas lieu.
 */
public final class CrewService {

    /** Invitations ou candidatures en attente au plus, par Équipage. */
    public static final int PENDING_MAX = 20;
    public static final int REASON_MAX = 60;

    private static volatile Clock clock = Clock.systemUTC();

    private final MinecraftServer server;
    private final CrewData data;

    private CrewService(MinecraftServer server, CrewData data) {
        this.server = server;
        this.data = data;
    }

    public static CrewService get(MinecraftServer server) {
        return new CrewService(server, SkyzerData.getDoubled(server, "crews", CrewData::load, CrewData::new, CrewData::new));
    }

    public static void setClockForTest(@Nullable Clock c) {
        clock = c == null ? Clock.systemUTC() : c;
    }

    public static long now() {
        return clock.millis();
    }

    /** Jour du serveur, pour les plafonds de retrait. */
    public static long today() {
        return Instant.ofEpochMilli(now()).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay();
    }

    void rebuildIndex() {
        CrewIndex.rebuild(data.crews.values());
    }

    // ---------------------------------------------------------------- lecture

    public Collection<Crew> all() {
        return Collections.unmodifiableCollection(data.crews.values());
    }

    public Optional<Crew> byId(UUID id) {
        return Optional.ofNullable(data.crews.get(id));
    }

    public Optional<Crew> of(UUID player) {
        UUID id = CrewIndex.crewOf(player);
        return id == null ? Optional.empty() : byId(id);
    }

    /** Par nom ou par sigle, sans casse ni accents. */
    public Optional<Crew> byName(String text) {
        String key = CrewNames.key(text);
        Optional<Crew> named = all().stream().filter(c -> CrewNames.key(c.name).equals(key)).findFirst();
        return named.isPresent() ? named : all().stream().filter(c -> CrewNames.key(c.tag).equals(key)).findFirst();
    }

    public boolean can(UUID player, CrewRight right) {
        return of(player).map(c -> c.can(player, right)).orElse(false);
    }

    public long vault(Crew crew) {
        return EconomyService.get(server).balance(crew.id());
    }

    /** Équipages qui invitent ce joueur. */
    public List<Crew> invitesFor(UUID player) {
        long now = now();
        return all().stream().filter(c -> c.invites.containsKey(player) && c.invites.get(player).expiresAt() > now).toList();
    }

    public List<ServerPlayer> online(Crew crew) {
        List<ServerPlayer> l = new ArrayList<>();
        for (CrewMember m : crew.members()) {
            ServerPlayer p = server.getPlayerList().getPlayer(m.id());
            if (p != null) {
                l.add(p);
            }
        }
        return l;
    }

    // ---------------------------------------------------------------- outils

    private static CrewResult fail(String key) {
        return CrewResult.fail(key);
    }

    /** L'Équipage du demandeur s'il a ce droit ({@code null} : il suffit d'en être membre). */
    @Nullable
    private Crew acting(ServerPlayer p, @Nullable CrewRight right) {
        if (!CrewConfig.enabled() || !Guard.realPlayer(p)) {
            return null;
        }
        Crew c = of(p.getUUID()).orElse(null);
        return c != null && (right == null || c.can(p.getUUID(), right)) ? c : null;
    }

    private String refusal(ServerPlayer p) {
        return of(p.getUUID()).isEmpty() ? "no_crew" : "no_right";
    }

    private void changed(Crew crew, CrewEvent.Kind kind, @Nullable UUID player) {
        data.setDirty();
        rebuildIndex();
        MinecraftForge.EVENT_BUS.post(new CrewEvent(crew, kind, player));
    }

    /** Message aux membres connectés. */
    public void announce(Crew crew, Component text) {
        Component line = Component.literal("[" + crew.tag + "] ").withStyle(s -> s.withColor(crew.crest.textColor()))
                .append(text.copy().withStyle(ChatFormatting.GRAY));
        online(crew).forEach(p -> p.sendSystemMessage(line));
    }

    /** Une ligne au registre des actions de l'Équipage ; un mot en « @ » est une clé de texte. */
    public void note(Crew crew, String who, String kind, Object... with) {
        crew.note(new Crew.Act(now(), who, kind, Arrays.stream(with).map(String::valueOf).toList()));
        data.setDirty();
    }

    private void note(Crew crew, ServerPlayer p, String kind, Object... with) {
        note(crew, p.getGameProfile().getName(), kind, with);
    }

    /** Le nom d'un rang, pour le registre. */
    private static String rankWord(Crew crew, CrewRank rank) {
        String own = crew.rankName(rank);
        return own != null ? own : "@crew.ui.rank." + rank.id();
    }

    private void mail(UUID to, Crew crew, String key, Object... args) {
        MailService.get(server).deliver(to, Mail.create(MailKind.SYSTEM, crew.name, Texts.tr("crew.mail." + key, args), "", List.of(), 0));
    }

    private boolean nameTaken(String name, @Nullable Crew except) {
        String key = CrewNames.key(name);
        return all().stream().anyMatch(c -> c != except && CrewNames.key(c.name).equals(key));
    }

    private boolean tagTaken(String tag, @Nullable Crew except) {
        String key = CrewNames.key(tag);
        return all().stream().anyMatch(c -> c != except && CrewNames.key(c.tag).equals(key));
    }

    @Nullable
    private String checkNames(String name, String tag, @Nullable Crew except) {
        String error = CrewNames.checkName(name, CrewConfig.forbidden());
        if (error == null) {
            error = CrewNames.checkTag(tag, CrewConfig.forbidden());
        }
        if (error == null && nameTaken(name, except)) {
            error = "name_taken";
        }
        return error == null && tagTaken(tag, except) ? "tag_taken" : error;
    }

    // ---------------------------------------------------------------- fonder, rejoindre, partir

    public CrewResult found(ServerPlayer p, String rawName, String rawTag, Crest crest) {
        if (!CrewConfig.enabled() || !Guard.realPlayer(p)) {
            return fail("disabled");
        }
        if (of(p.getUUID()).isPresent()) {
            return fail("already_in_crew");
        }
        String name = CrewNames.clean(rawName);
        String tag = CrewNames.clean(rawTag);
        String error = checkNames(name, tag, null);
        if (error != null) {
            return fail(error);
        }
        EconomyService eco = EconomyService.get(server);
        long price = CrewConfig.foundCents();
        if (price > 0 && !eco.destroy(p.getUUID(), price, TxType.CREW, "crew:found").ok()) {
            return fail("too_poor");
        }
        Crew crew = new Crew(UUID.randomUUID(), name, tag, now());
        crew.crest = crest;
        crew.members.put(p.getUUID(), new CrewMember(p.getUUID(), p.getGameProfile().getName(), CrewRank.CAPTAIN, now()));
        data.crews.put(crew.id(), crew);
        eco.openShared(crew.id(), name);
        forgetPending(p.getUUID());
        ChroniclesService chronicles = ChroniclesService.get(server);
        chronicles.foundTeam(p.getUUID(), crew.id());
        changed(crew, CrewEvent.Kind.FOUNDED, p.getUUID());
        chronicles.onTeamChanged(p.getUUID());
        return CrewResult.ok("founded");
    }

    /** Un joueur qui entre quelque part n'attend plus rien ailleurs. */
    private void forgetPending(UUID player) {
        for (Crew c : data.crews.values()) {
            c.invites.remove(player);
            c.applications.remove(player);
        }
    }

    private void purge(Crew crew) {
        long now = now();
        boolean changed = crew.invites.values().removeIf(x -> x.expiresAt() <= now);
        changed |= crew.applications.values().removeIf(x -> x.expiresAt() <= now);
        if (changed) {
            data.setDirty();
        }
    }

    public CrewResult invite(ServerPlayer p, UUID target, String targetName) {
        Crew crew = acting(p, CrewRight.INVITE);
        if (crew == null) {
            return fail(refusal(p));
        }
        purge(crew);
        if (crew.members.containsKey(target)) {
            return fail("already_member");
        }
        if (crew.applications.containsKey(target)) {
            return acceptApplication(p, target);
        }
        if (crew.members.size() >= CrewPermissions.maxMembers(crew)) {
            return fail("full");
        }
        if (crew.invites.size() >= PENDING_MAX && !crew.invites.containsKey(target)) {
            return fail("too_many_invites");
        }
        boolean renewed = crew.invites.put(target, new Crew.Pending(targetName, p.getGameProfile().getName(), now() + CrewConfig.inviteMillis())) != null;
        changed(crew, CrewEvent.Kind.CHANGED, null);
        ServerPlayer online = server.getPlayerList().getPlayer(target);
        if (online != null) {
            String command = "/crew join " + crew.name;
            online.sendSystemMessage(Texts.tr("crew.notice.invited", p.getGameProfile().getName(), crew.name).append(" ")
                    .append(Texts.tr("crew.notice.invited_click").withStyle(s -> s.withColor(ChatFormatting.AQUA).withUnderlined(true)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(command))))));
        } else if (!renewed) {
            mail(target, crew, "invite", crew.name);
        }
        return CrewResult.ok("invited");
    }

    public CrewResult cancelInvite(ServerPlayer p, UUID target) {
        Crew crew = acting(p, CrewRight.INVITE);
        if (crew == null) {
            return fail(refusal(p));
        }
        if (crew.invites.remove(target) == null) {
            return fail("unknown_invite");
        }
        changed(crew, CrewEvent.Kind.CHANGED, null);
        return CrewResult.ok("invite_cancelled");
    }

    public CrewResult declineInvite(ServerPlayer p, UUID crewId) {
        Crew crew = data.crews.get(crewId);
        if (crew == null || crew.invites.remove(p.getUUID()) == null) {
            return fail("unknown_invite");
        }
        changed(crew, CrewEvent.Kind.CHANGED, null);
        return CrewResult.ok("invite_declined");
    }

    /** Accepte l'invitation de cet Équipage, ou s'y porte candidat s'il est ouvert. */
    public CrewResult join(ServerPlayer p, UUID crewId) {
        if (!CrewConfig.enabled() || !Guard.realPlayer(p)) {
            return fail("disabled");
        }
        if (of(p.getUUID()).isPresent()) {
            return fail("already_in_crew");
        }
        Crew crew = data.crews.get(crewId);
        if (crew == null) {
            return fail("unknown_crew");
        }
        purge(crew);
        if (crew.invites.containsKey(p.getUUID())) {
            return enter(crew, p.getUUID(), p.getGameProfile().getName()) ? CrewResult.ok("joined") : fail("full");
        }
        if (!crew.open) {
            return fail("not_invited");
        }
        if (crew.applications.size() >= PENDING_MAX && !crew.applications.containsKey(p.getUUID())) {
            return fail("too_many_applications");
        }
        String name = p.getGameProfile().getName();
        if (crew.applications.put(p.getUUID(), new Crew.Pending(name, name, now() + CrewConfig.inviteMillis())) == null) {
            announce(crew, Texts.tr("crew.notice.applied", name));
        }
        changed(crew, CrewEvent.Kind.CHANGED, null);
        return CrewResult.ok("applied");
    }

    public CrewResult acceptApplication(ServerPlayer p, UUID candidate) {
        Crew crew = acting(p, CrewRight.INVITE);
        if (crew == null) {
            return fail(refusal(p));
        }
        purge(crew);
        Crew.Pending pending = crew.applications.get(candidate);
        if (pending == null || of(candidate).isPresent()) {
            return fail("unknown_application");
        }
        if (!enter(crew, candidate, pending.name())) {
            return fail("full");
        }
        if (server.getPlayerList().getPlayer(candidate) == null) {
            mail(candidate, crew, "accepted", crew.name);
        }
        return CrewResult.ok("application_accepted");
    }

    public CrewResult refuseApplication(ServerPlayer p, UUID candidate) {
        Crew crew = acting(p, CrewRight.INVITE);
        if (crew == null) {
            return fail(refusal(p));
        }
        if (crew.applications.remove(candidate) == null) {
            return fail("unknown_application");
        }
        changed(crew, CrewEvent.Kind.CHANGED, null);
        ServerPlayer online = server.getPlayerList().getPlayer(candidate);
        if (online != null) {
            online.sendSystemMessage(Texts.tr("crew.mail.refused", crew.name));
        } else {
            mail(candidate, crew, "refused", crew.name);
        }
        return CrewResult.ok("application_refused");
    }

    private boolean enter(Crew crew, UUID player, String name) {
        if (crew.members.size() >= CrewPermissions.maxMembers(crew)) {
            return false;
        }
        forgetPending(player);
        crew.members.put(player, new CrewMember(player, name, CrewRank.RECRUIT, now()));
        ChroniclesService chronicles = ChroniclesService.get(server);
        chronicles.joinTeam(player, crew.id());
        changed(crew, CrewEvent.Kind.JOINED, player);
        chronicles.onTeamChanged(player);
        note(crew, name, "join");
        announce(crew, Texts.tr("crew.notice.joined", name));
        return true;
    }

    /** Retire un membre : droits perdus dans le même appel ({@link CrewEvent} ferme ce qu'il avait d'ouvert). */
    private void remove(Crew crew, UUID player) {
        crew.members.remove(player);
        ChroniclesService chronicles = ChroniclesService.get(server);
        chronicles.leaveTeam(player, crew.id());
        changed(crew, CrewEvent.Kind.LEFT, player);
        chronicles.onTeamChanged(player);
    }

    public CrewResult leave(ServerPlayer p) {
        Crew crew = acting(p, null);
        if (crew == null) {
            return fail("no_crew");
        }
        if (crew.captain().id().equals(p.getUUID())) {
            return fail("captain_leave");
        }
        remove(crew, p.getUUID());
        note(crew, p, "leave");
        announce(crew, Texts.tr("crew.notice.left", p.getGameProfile().getName()));
        return CrewResult.ok("left");
    }

    public CrewResult kick(ServerPlayer p, UUID target) {
        Crew crew = acting(p, CrewRight.KICK);
        if (crew == null) {
            return fail(refusal(p));
        }
        CrewMember m = crew.members.get(target);
        if (m == null) {
            return fail("unknown_member");
        }
        if (!crew.members.get(p.getUUID()).rank.above(m.rank)) {
            return fail("rank_too_high");
        }
        remove(crew, target);
        note(crew, p, "kick", m.name);
        announce(crew, Texts.tr("crew.notice.kicked", m.name, p.getGameProfile().getName()));
        ServerPlayer online = server.getPlayerList().getPlayer(target);
        if (online != null) {
            online.sendSystemMessage(Texts.tr("crew.notice.you_kicked", crew.name));
        } else {
            mail(target, crew, "kicked", crew.name);
        }
        return CrewResult.ok("kicked");
    }

    // ---------------------------------------------------------------- commandement

    public CrewResult setRank(ServerPlayer p, UUID target, @Nullable CrewRank rank) {
        Crew crew = acting(p, CrewRight.MANAGE);
        if (crew == null) {
            return fail(refusal(p));
        }
        CrewMember m = crew.members.get(target);
        if (m == null || rank == null) {
            return fail("unknown_member");
        }
        if (!CrewRules.canSetRank(crew.members.get(p.getUUID()).rank, m.rank, rank)) {
            return fail("rank_too_high");
        }
        m.rank = rank;
        note(crew, p, "rank", m.name, rankWord(crew, rank));
        changed(crew, CrewEvent.Kind.CHANGED, target);
        announce(crew, Texts.tr("crew.notice.rank", m.name, rankText(crew, rank)));
        return CrewResult.ok("rank_set");
    }

    public static Component rankText(Crew crew, CrewRank rank) {
        String own = crew.rankName(rank);
        return own != null ? Component.literal(own) : Texts.tr("crew.ui.rank." + rank.id());
    }

    private void handOver(Crew crew, CrewMember next) {
        crew.captain().rank = CrewRank.SECOND;
        next.rank = CrewRank.CAPTAIN;
        changed(crew, CrewEvent.Kind.CHANGED, next.id());
        announce(crew, Texts.tr("crew.notice.captain", next.name));
    }

    public CrewResult transfer(ServerPlayer p, UUID target) {
        Crew crew = acting(p, null);
        if (crew == null) {
            return fail("no_crew");
        }
        if (!crew.captain().id().equals(p.getUUID())) {
            return fail("captain_only");
        }
        CrewMember next = crew.members.get(target);
        if (next == null || next.rank == CrewRank.CAPTAIN) {
            return fail("unknown_member");
        }
        note(crew, p, "captain", next.name);
        handOver(crew, next);
        return CrewResult.ok("transferred");
    }

    /** Pas vu depuis le délai au bout duquel un Capitaine peut être remplacé. */
    private boolean absent(CrewMember m) {
        return server.getPlayerList().getPlayer(m.id()) == null && now() - PlayerRecords.get(server).byId(m.id()).map(r -> r.lastSeen())
                .orElse(m.joinedAt()) >= CrewConfig.captainAbsentMillis();
    }

    /** Vrai si ce joueur peut reprendre le commandement d'un Capitaine absent (E3.3). */
    public boolean canTakeOver(Crew crew, UUID player) {
        UUID captain = crew.captain().id();
        if (server.getPlayerList().getPlayer(captain) != null) {
            return false;
        }
        return absent(crew.captain()) && CrewRules.successor(crew.members(), m -> m.id().equals(player) || !absent(m)).map(m -> m.id().equals(player)).orElse(false);
    }

    public CrewResult takeOver(ServerPlayer p) {
        Crew crew = acting(p, null);
        if (crew == null) {
            return fail("no_crew");
        }
        if (!canTakeOver(crew, p.getUUID())) {
            return fail("captain_present");
        }
        mail(crew.captain().id(), crew, "replaced", p.getGameProfile().getName(), crew.name);
        note(crew, p, "take_over");
        handOver(crew, crew.members.get(p.getUUID()));
        return CrewResult.ok("took_over");
    }

    /** {@code confirm} doit être le nom de l'Équipage : c'est la seconde confirmation. */
    public CrewResult dissolve(ServerPlayer p, String confirm) {
        Crew crew = acting(p, null);
        if (crew == null) {
            return fail("no_crew");
        }
        if (!crew.captain().id().equals(p.getUUID())) {
            return fail("captain_only");
        }
        if (!CrewNames.key(confirm).equals(CrewNames.key(crew.name))) {
            return fail("confirm_name");
        }
        return dissolve(crew);
    }

    private CrewResult dissolve(Crew crew) {
        EconomyService eco = EconomyService.get(server);
        UUID captain = crew.captain().id();
        long cents = eco.balance(crew.id());
        if (cents > 0 && !eco.transfer(crew.id(), captain, cents, TxType.CREW, "crew:dissolve").ok()) {
            return fail("captain_balance_full");
        }
        announce(crew, Texts.tr("crew.notice.dissolved", crew.name));
        ChroniclesService chronicles = ChroniclesService.get(server);
        crew.members().forEach(m -> chronicles.leaveTeam(m.id(), crew.id()));
        for (Crew other : data.crews.values()) {
            other.allies.remove(crew.id());
            other.allyRequests.remove(crew.id());
            other.allyDenied.remove(crew.id());
        }
        data.crews.remove(crew.id());
        eco.closeShared(crew.id());
        chronicles.dropTeam(crew.id());
        changed(crew, CrewEvent.Kind.DISSOLVED, null);
        for (CrewMember m : crew.members()) {
            chronicles.onTeamChanged(m.id());
            mail(m.id(), crew, "dissolved", crew.name);
        }
        return CrewResult.ok("dissolved");
    }

    // ---------------------------------------------------------------- réglages

    public CrewResult rename(ServerPlayer p, String rawName, String rawTag) {
        Crew crew = acting(p, CrewRight.MANAGE);
        if (crew == null) {
            return fail(refusal(p));
        }
        String name = CrewNames.clean(rawName);
        String tag = CrewNames.clean(rawTag);
        if (name.equals(crew.name) && tag.equals(crew.tag)) {
            return fail("same_name");
        }
        if (crew.renamedAt > 0 && now() - crew.renamedAt < CrewConfig.renameMillis()) {
            return fail("rename_too_soon");
        }
        String error = checkNames(name, tag, crew);
        if (error != null) {
            return fail(error);
        }
        applyNames(crew, name, tag);
        note(crew, p, "name", name, tag);
        return CrewResult.ok("renamed");
    }

    private void applyNames(Crew crew, String name, String tag) {
        crew.name = name;
        crew.tag = tag;
        crew.renamedAt = now();
        EconomyService.get(server).openShared(crew.id(), name);
        changed(crew, CrewEvent.Kind.CHANGED, null);
    }

    public CrewResult setCrest(ServerPlayer p, Crest crest) {
        Crew crew = acting(p, CrewRight.MANAGE);
        if (crew == null) {
            return fail(refusal(p));
        }
        crew.crest = crest;
        changed(crew, CrewEvent.Kind.CHANGED, null);
        return CrewResult.ok("saved");
    }

    public CrewResult setFlags(ServerPlayer p, boolean open, boolean friendlyFire, boolean protectAllies) {
        Crew crew = acting(p, CrewRight.MANAGE);
        if (crew == null) {
            return fail(refusal(p));
        }
        if (crew.friendlyFire != friendlyFire) {
            announce(crew, Texts.tr(friendlyFire ? "crew.notice.fire_on" : "crew.notice.fire_off"));
        }
        crew.open = open;
        crew.friendlyFire = friendlyFire;
        crew.protectAllies = protectAllies;
        note(crew, p, "flags");
        changed(crew, CrewEvent.Kind.CHANGED, null);
        return CrewResult.ok("saved");
    }

    /** Droits, plafond et nom d'un rang : le Capitaine seulement, et jamais pour son propre rang (sauf le nom). */
    public CrewResult setRight(ServerPlayer p, @Nullable CrewRank rank, @Nullable CrewRight right, boolean allowed) {
        Crew crew = acting(p, null);
        if (crew == null) {
            return fail("no_crew");
        }
        if (!crew.captain().id().equals(p.getUUID()) || rank == null || rank == CrewRank.CAPTAIN || right == null) {
            return fail("captain_only");
        }
        if (allowed) {
            crew.rights.get(rank).add(right);
        } else {
            crew.rights.get(rank).remove(right);
        }
        note(crew, p, allowed ? "right_on" : "right_off", rankWord(crew, rank), "@crew.ui.right." + right.id());
        changed(crew, CrewEvent.Kind.CHANGED, null);
        return CrewResult.ok("saved");
    }

    public CrewResult setCap(ServerPlayer p, @Nullable CrewRank rank, long cents) {
        Crew crew = acting(p, null);
        if (crew == null) {
            return fail("no_crew");
        }
        if (!crew.captain().id().equals(p.getUUID()) || rank == null || rank == CrewRank.CAPTAIN) {
            return fail("captain_only");
        }
        if (cents < CrewRules.UNLIMITED || cents > Money.MAX_CENTS) {
            return fail("invalid_amount");
        }
        crew.caps.put(rank, cents);
        note(crew, p, "cap", rankWord(crew, rank), cents == CrewRules.UNLIMITED ? "∞" : Money.format(cents, java.util.Locale.FRANCE));
        changed(crew, CrewEvent.Kind.CHANGED, null);
        return CrewResult.ok("saved");
    }

    /** Un nom vide rend au rang son nom d'origine. */
    public CrewResult setRankName(ServerPlayer p, @Nullable CrewRank rank, String rawName) {
        Crew crew = acting(p, CrewRight.MANAGE);
        if (crew == null) {
            return fail(refusal(p));
        }
        String name = CrewNames.clean(rawName);
        if (rank == null) {
            return fail("rank_name");
        }
        if (name.isEmpty()) {
            crew.rankNames.remove(rank);
        } else if (name.length() > CrewNames.RANK_MAX || CrewNames.checkName(name.length() < CrewNames.NAME_MIN ? name + "aa" : name, CrewConfig.forbidden()) != null) {
            return fail("rank_name");
        } else {
            crew.rankNames.put(rank, name);
        }
        changed(crew, CrewEvent.Kind.CHANGED, null);
        return CrewResult.ok("saved");
    }

    /** Chacun choisit s'il montre sa position à son Équipage. */
    public CrewResult setShareLocation(ServerPlayer p, boolean share) {
        Crew crew = acting(p, null);
        if (crew == null) {
            return fail("no_crew");
        }
        crew.members.get(p.getUUID()).shareLocation = share;
        changed(crew, CrewEvent.Kind.CHANGED, null);
        return CrewResult.ok("saved");
    }

    // ---------------------------------------------------------------- alliances

    /** Demande une alliance, ou accepte celle que l'autre a demandée. */
    public CrewResult ally(ServerPlayer p, UUID otherId) {
        Crew crew = acting(p, CrewRight.MANAGE);
        if (crew == null) {
            return fail(refusal(p));
        }
        Crew other = data.crews.get(otherId);
        if (other == null || other == crew) {
            return fail("unknown_crew");
        }
        if (crew.allies.contains(otherId)) {
            return fail("already_allied");
        }
        if (crew.allies.size() >= CrewConfig.maxAllies() || other.allies.size() >= CrewConfig.maxAllies()) {
            return fail("too_many_allies");
        }
        if (crew.allyRequests.remove(otherId)) {
            other.allyRequests.remove(crew.id());
            crew.allies.add(otherId);
            other.allies.add(crew.id());
            note(crew, p, "ally", other.name);
            note(other, p, "ally", crew.name);
            changed(crew, CrewEvent.Kind.CHANGED, null);
            changed(other, CrewEvent.Kind.CHANGED, null);
            announce(crew, Texts.tr("crew.notice.allied", other.name));
            announce(other, Texts.tr("crew.notice.allied", crew.name));
            return CrewResult.ok("allied");
        }
        if (other.allyRequests.add(crew.id())) {
            announce(other, Texts.tr("crew.notice.ally_request", crew.name));
            changed(other, CrewEvent.Kind.CHANGED, null);
        }
        return CrewResult.ok("ally_requested");
    }

    /** Rompt une alliance, refuse ou retire une demande. */
    public CrewResult unally(ServerPlayer p, UUID otherId) {
        Crew crew = acting(p, CrewRight.MANAGE);
        if (crew == null) {
            return fail(refusal(p));
        }
        Crew other = data.crews.get(otherId);
        boolean allied = crew.allies.remove(otherId);
        crew.allyDenied.remove(otherId);
        boolean pending = crew.allyRequests.remove(otherId);
        if (other != null) {
            other.allies.remove(crew.id());
            other.allyDenied.remove(crew.id());
            pending |= other.allyRequests.remove(crew.id());
        }
        if (!allied && !pending) {
            return fail("unknown_crew");
        }
        changed(crew, CrewEvent.Kind.CHANGED, null);
        if (other != null) {
            changed(other, CrewEvent.Kind.CHANGED, null);
            if (allied) {
                note(crew, p, "unally", other.name);
                note(other, p, "unally", crew.name);
                announce(crew, Texts.tr("crew.notice.unallied", other.name));
                announce(other, Texts.tr("crew.notice.unallied", crew.name));
            }
        }
        return CrewResult.ok(allied ? "unallied" : "ally_refused");
    }

    /** Ce que cet allié peut faire chez nous, là où les alliés sont admis. */
    public CrewResult setAllyRight(ServerPlayer p, UUID ally, Set<DomainAction> actions, boolean allowed) {
        Crew crew = acting(p, CrewRight.MANAGE);
        if (crew == null) {
            return fail(refusal(p));
        }
        Crew other = data.crews.get(ally);
        if (other == null || !crew.allies.contains(ally) || actions.isEmpty()) {
            return fail("unknown_crew");
        }
        Set<DomainAction> denied = crew.allyDenied.computeIfAbsent(ally, k -> EnumSet.noneOf(DomainAction.class));
        if (allowed) {
            denied.removeAll(actions);
        } else {
            denied.addAll(actions);
        }
        if (denied.isEmpty()) {
            crew.allyDenied.remove(ally);
        }
        note(crew, p, "ally_rights", other.name);
        changed(crew, CrewEvent.Kind.CHANGED, null);
        return CrewResult.ok("saved");
    }

    // ---------------------------------------------------------------- Caisse

    private static String reason(String raw) {
        String s = CrewNames.clean(raw).replaceAll("\\p{Cntrl}|§", "");
        return s.length() > REASON_MAX ? s.substring(0, REASON_MAX) : s;
    }


    public CrewResult deposit(ServerPlayer p, long cents, String reason) {
        Crew crew = acting(p, CrewRight.DEPOSIT);
        if (crew == null) {
            return fail(refusal(p));
        }
        if (cents <= 0) {
            return fail("invalid_amount");
        }
        EconomyService eco = EconomyService.get(server);
        if (eco.balance(p.getUUID()) < cents) {
            return fail("too_poor");
        }
        if (!eco.transfer(p.getUUID(), crew.id(), cents, TxType.CREW, "crew:deposit").ok()) {
            return fail("balance_full");
        }
        crew.log(new Crew.LedgerEntry(now(), p.getGameProfile().getName(), "deposit", cents, reason(reason)));
        changed(crew, CrewEvent.Kind.CHANGED, null);
        return CrewResult.ok("deposited");
    }

    /** Une quête finie ensemble : l'argent va dans la Caisse, au nom de celui qui a réclamé. */
    public void reward(UUID crewId, String by, long cents, String ref) {
        Crew crew = data.crews.get(crewId);
        if (crew == null || cents <= 0) {
            return;
        }
        EconomyService.get(server).credit(crewId, cents, TxType.REWARD, ref);
        crew.log(new Crew.LedgerEntry(now(), by, "quest", cents, ""));
        changed(crew, CrewEvent.Kind.CHANGED, null);
    }

    public CrewResult withdraw(ServerPlayer p, long cents, String reason) {
        Crew crew = acting(p, CrewRight.WITHDRAW);
        if (crew == null) {
            return fail(refusal(p));
        }
        if (cents <= 0) {
            return fail("invalid_amount");
        }
        CrewMember m = crew.members.get(p.getUUID());
        long day = today();
        if (!CrewRules.withinCap(crew.cap(m.rank), m.withdrawnOn(day), cents)) {
            return fail("over_cap");
        }
        EconomyService eco = EconomyService.get(server);
        if (eco.balance(crew.id()) < cents) {
            return fail("vault_poor");
        }
        if (!eco.transfer(crew.id(), p.getUUID(), cents, TxType.CREW, "crew:withdraw").ok()) {
            return fail("balance_full");
        }
        m.withdrawnCents = m.withdrawnOn(day) + cents;
        m.withdrawDay = day;
        crew.log(new Crew.LedgerEntry(now(), m.name, "withdraw", -cents, reason(reason)));
        changed(crew, CrewEvent.Kind.CHANGED, null);
        return CrewResult.ok("withdrawn");
    }

    /**
     * Dépense de la Caisse pour l'Équipage lui-même (Domaine, entretien) : détruite, notée à l'historique, sans plafond.
     * L'appelant a déjà vérifié les droits.
     */
    public boolean spend(Crew crew, long cents, TxType type, String kind, String who) {
        if (cents <= 0) {
            return cents == 0;
        }
        if (!EconomyService.get(server).destroy(crew.id(), cents, type, "crew:" + kind).ok()) {
            return false;
        }
        crew.log(new Crew.LedgerEntry(now(), who, kind, -cents, ""));
        changed(crew, CrewEvent.Kind.CHANGED, null);
        return true;
    }

    /** Versement à la Caisse (Contrat, remboursement, loyer). */
    public boolean earn(Crew crew, long cents, TxType type, String kind, String who) {
        if (cents <= 0) {
            return cents == 0;
        }
        if (!EconomyService.get(server).credit(crew.id(), cents, type, "crew:" + kind).ok()) {
            return false;
        }
        crew.log(new Crew.LedgerEntry(now(), who, kind, cents, ""));
        changed(crew, CrewEvent.Kind.CHANGED, null);
        return true;
    }

    // ---------------------------------------------------------------- staff et connexion

    public CrewResult staffRename(Crew crew, String rawName, String rawTag) {
        String name = CrewNames.clean(rawName);
        String tag = CrewNames.clean(rawTag);
        String error = checkNames(name, tag, crew);
        if (error != null) {
            return fail(error);
        }
        applyNames(crew, name, tag);
        return CrewResult.ok("renamed");
    }

    public CrewResult staffTransfer(Crew crew, UUID target) {
        CrewMember next = crew.members.get(target);
        if (next == null || next.rank == CrewRank.CAPTAIN) {
            return fail("unknown_member");
        }
        handOver(crew, next);
        return CrewResult.ok("transferred");
    }

    public CrewResult staffDissolve(Crew crew) {
        return dissolve(crew);
    }

    /** À l'entrée : le pseudo suit, et le joueur apprend ses invitations en attente. */
    void onLogin(ServerPlayer p) {
        Crew crew = of(p.getUUID()).orElse(null);
        if (crew != null) {
            CrewMember m = crew.members.get(p.getUUID());
            if (!m.name.equals(p.getGameProfile().getName())) {
                m.name = p.getGameProfile().getName();
                data.setDirty();
            }
            if (canTakeOver(crew, p.getUUID())) {
                p.sendSystemMessage(Texts.tr("crew.notice.can_take_over"));
            }
            return;
        }
        for (Crew c : invitesFor(p.getUUID())) {
            p.sendSystemMessage(Texts.tr("crew.notice.pending_invite", c.name));
        }
    }

}
