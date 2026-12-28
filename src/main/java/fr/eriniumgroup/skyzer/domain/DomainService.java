package fr.eriniumgroup.skyzer.domain;

import fr.eriniumgroup.skyzer.chronicles.objective.QuestEvent;
import fr.eriniumgroup.skyzer.chronicles.tracking.QuestEvents;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.crew.Crew;
import fr.eriniumgroup.skyzer.crew.CrewConfig;
import fr.eriniumgroup.skyzer.crew.CrewEvent;
import fr.eriniumgroup.skyzer.crew.CrewIndex;
import fr.eriniumgroup.skyzer.crew.CrewNames;
import fr.eriniumgroup.skyzer.crew.CrewRight;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import fr.eriniumgroup.skyzer.protection.ProtectedBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.common.MinecraftForge;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Tout ce qui modifie un Domaine passe ici, sur le fil serveur, droits vérifiés à chaque demande. */
public final class DomainService {

    /** Chunks achetés ou libérés au plus en une demande. */
    public static final int BATCH_MAX = 128;
    public static final int GRANTS_MAX = 64;
    public static final int LOCKS_MAX = 256;
    /** Coffres qu'un membre peut verrouiller à son nom. */
    public static final int OWN_LOCKS_MAX = 32;
    public static final int NAME_MAX = 24;

    private final MinecraftServer server;
    private final DomainData data;

    private DomainService(MinecraftServer server, DomainData data) {
        this.server = server;
        this.data = data;
    }

    public static DomainService get(MinecraftServer server) {
        return new DomainService(server, SkyzerData.getDoubled(server, "domains", DomainData::load, DomainData::new, DomainData::lost));
    }

    /** Même horloge que les Équipages. */
    public static long now() {
        return CrewService.now();
    }

    /** Horloge de l'entretien, des baux et des sursis : elle s'arrête avec le serveur. */
    public long clock() {
        return data.clock;
    }

    MinecraftServer server() {
        return server;
    }

    void dirty() {
        data.setDirty();
    }

    void rebuildIndex() {
        DomainIndex.rebuild(data.domains.values(), data.locked);
    }

    // ---------------------------------------------------------------- lecture

    public Collection<Domain> all() {
        return Collections.unmodifiableCollection(data.domains.values());
    }

    public Optional<Domain> byId(UUID id) {
        return Optional.ofNullable(data.domains.get(id));
    }

    public List<Domain> of(DomainOwner owner) {
        return all().stream().filter(d -> d.owner.equals(owner)).toList();
    }

    /** Les Domaines où ce joueur est chez lui : les siens, puis ceux de son Équipage. */
    public List<Domain> homesOf(UUID player) {
        List<Domain> l = new ArrayList<>(of(DomainOwner.player(player)));
        UUID crew = CrewIndex.crewOf(player);
        if (crew != null) {
            l.addAll(of(DomainOwner.crew(crew)));
        }
        return l;
    }

    public int chunksOf(DomainOwner owner) {
        return of(owner).stream().mapToInt(Domain::size).sum();
    }

    public int maxChunks(DomainOwner owner) {
        Integer fixed = data.limits.get(owner.id());
        return fixed != null ? fixed : Math.max(DomainConfig.maxChunks(owner.crew()), DomainPermissions.best(server, owner, DomainPermissions.MAX_CHUNKS));
    }

    public int maxDomains(DomainOwner owner) {
        int outposts = of(owner).stream().mapToInt(d -> d.active(Upgrade.OUTPOST)).max().orElse(0);
        return Math.max(DomainConfig.maxDomains(owner.crew()), DomainPermissions.best(server, owner, DomainPermissions.MAX_DOMAINS)) + outposts;
    }

    /** Chunks que ce Domaine peut garder chargés. */
    public int loadable(Domain d) {
        return Math.max(Upgrade.anchored(d.active(Upgrade.ANCHOR)), DomainPermissions.best(server, d.owner, DomainPermissions.MAX_LOADED));
    }

    /** Le même, quand le propriétaire en garde déjà {@code used} ailleurs : une amélioration compte pour son seul Domaine, une permission pour tous. */
    int loadable(Domain d, int used) {
        return Math.max(Upgrade.anchored(d.active(Upgrade.ANCHOR)), DomainPermissions.best(server, d.owner, DomainPermissions.MAX_LOADED) - used);
    }

    /** Chunks achetés par ce propriétaire, tous Domaines compris : le prix du suivant en dépend. */
    public int boughtBy(DomainOwner owner) {
        return of(owner).stream().mapToInt(d -> d.bought.size()).sum();
    }

    /** Jamais d'entretien en solo : personne d'autre ne convoite la terre. */
    public boolean upkeepOn() {
        return DomainConfig.upkeep() && DomainConfig.upkeepCents() > 0 && !server.isSingleplayer();
    }

    public long weekly(Domain d) {
        return upkeepOn() ? UpkeepRules.weekly(d.bought.size(), DomainConfig.upkeepCents()) : 0;
    }

    /** Avance au-delà d'une semaine, rendue quand la dernière terre achetée s'en va : la première semaine est offerte, jamais rendue. */
    public long prepaid(Domain d) {
        return (long) Math.floor(Math.max(0, d.paidUntil - data.clock - UpkeepRules.WEEK) / (double) UpkeepRules.WEEK * weekly(d));
    }

    public boolean anyOnline(DomainOwner owner) {
        return server.getPlayerList().getPlayers().stream().anyMatch(p -> owner.crew()
                ? owner.id().equals(CrewIndex.crewOf(p.getUUID())) : owner.id().equals(p.getUUID()));
    }

    public long balance(DomainOwner owner) {
        return EconomyService.get(server).balance(owner.id());
    }

    public String nameOf(DomainOwner owner) {
        return owner.crew() ? CrewService.get(server).byId(owner.id()).map(Crew::name).orElse("?") : EconomyService.get(server).nameOf(owner.id());
    }

    /** Prix de ces {@code count} chunks pour ce Domaine, maintenant. */
    public long price(Domain d, int count) {
        return DomainRules.price(DomainConfig.baseCents(), DomainConfig.step(), boughtBy(d.owner), count);
    }

    // ---------------------------------------------------------------- outils

    private static DomainResult fail(String key, Object... args) {
        return DomainResult.fail(key, args);
    }

    void changed(Domain d, DomainEvent.Kind kind) {
        data.setDirty();
        rebuildIndex();
        MinecraftForge.EVENT_BUS.post(new DomainEvent(d, kind));
    }

    @Nullable
    DomainResult refusal(ServerPlayer p, Domain d) {
        if (!Guard.realPlayer(p) || data.domains.get(d.id) != d) {
            return fail("gone");
        }
        return DomainAccess.canManage(d, p.getUUID()) ? null : fail("no_right");
    }

    /** Ceux qui reçoivent les courriers du Domaine : le joueur, ou les membres qui le gèrent. */
    List<UUID> managers(DomainOwner owner) {
        if (!owner.crew()) {
            return List.of(owner.id());
        }
        return CrewService.get(server).byId(owner.id()).map(c -> c.members().stream().map(m -> m.id())
                .filter(id -> CrewIndex.can(id, CrewRight.DOMAIN)).toList()).orElse(List.of());
    }

    void mail(UUID to, String key, Object... args) {
        MailService.get(server).deliver(to, Mail.create(MailKind.SYSTEM, Texts.tr("domain.mail.sender").getString(),
                Texts.tr("domain.mail." + key, args), "", List.of(), 0));
    }

    void mailManagers(Domain d, String key, Object... args) {
        managers(d.owner).forEach(id -> mail(id, key, args));
    }

    /** Une ligne au registre de l'Équipage à qui est cette terre. */
    void note(Domain d, String who, String kind, Object... with) {
        if (d.owner.crew()) {
            CrewService crews = CrewService.get(server);
            crews.byId(d.owner.id()).ifPresent(c -> crews.note(c, who, kind, with));
        }
    }

    void note(Domain d, ServerPlayer p, String kind, Object... with) {
        note(d, p.getGameProfile().getName(), kind, with);
    }

    /** Un autre que le Capitaine rend de la terre : il l'apprend. */
    private void tellCaptain(ServerPlayer p, Domain d, String key, Object... args) {
        if (d.owner.crew()) {
            CrewService.get(server).byId(d.owner.id()).map(c -> c.captain().id()).filter(id -> !id.equals(p.getUUID())).ifPresent(id -> mail(id, key, args));
        }
    }

    boolean pay(DomainOwner owner, long cents, String kind, String who) {
        if (cents <= 0) {
            return true;
        }
        if (owner.crew()) {
            CrewService crews = CrewService.get(server);
            return crews.byId(owner.id()).map(c -> crews.spend(c, cents, TxType.DOMAIN, kind, who)).orElse(false);
        }
        return EconomyService.get(server).destroy(owner.id(), cents, TxType.DOMAIN, "domain:" + kind).ok();
    }

    boolean refund(DomainOwner owner, long cents, String kind, String who) {
        if (cents <= 0) {
            return true;
        }
        if (owner.crew()) {
            CrewService crews = CrewService.get(server);
            return crews.byId(owner.id()).map(c -> crews.earn(c, cents, TxType.DOMAIN, kind, who)).orElse(false);
        }
        return EconomyService.get(server).credit(owner.id(), cents, TxType.DOMAIN, "domain:" + kind).ok();
    }

    /** D'un joueur au propriétaire d'un Domaine, sans taxe : tout passe, ou rien. */
    boolean move(UUID from, DomainOwner to, long cents, String kind, String who) {
        if (cents <= 0) {
            return true;
        }
        EconomyService eco = EconomyService.get(server);
        if (!to.crew()) {
            return eco.transfer(from, to.id(), cents, TxType.DOMAIN, "domain:" + kind).ok();
        }
        if (!eco.debit(from, cents, TxType.DOMAIN, "domain:" + kind).ok()) {
            return false;
        }
        if (refund(to, cents, kind, who)) {
            return true;
        }
        eco.credit(from, cents, TxType.DOMAIN, "domain:" + kind);
        return false;
    }

    // ---------------------------------------------------------------- créer, retirer

    /** Première raison qui empêche de lier un Domaine ici ; {@code null} : possible. */
    @Nullable
    public DomainResult whyNotCreate(DomainOwner owner, ServerLevel level, BlockPos pos) {
        if (!DomainConfig.enabled() || data.locked) {
            return fail("disabled");
        }
        if (of(owner).size() >= maxDomains(owner)) {
            return fail(owner.crew() ? "too_many_crew" : "too_many", maxDomains(owner));
        }
        if (chunksOf(owner) + 9 > maxChunks(owner)) {
            return fail("too_big", maxChunks(owner));
        }
        for (long c : DomainRules.core(pos.getX() >> 4, pos.getZ() >> 4)) {
            DomainResult r = DomainPlaces.whyNot(level, c, owner, null);
            if (r != null) {
                return r;
            }
        }
        return null;
    }

    /** Au nom de qui ce joueur pose une Balise ; {@code null} s'il n'a pas ce droit dans son Équipage. */
    @Nullable
    public DomainOwner ownerFor(ServerPlayer p, boolean crew) {
        if (!crew) {
            return DomainOwner.player(p.getUUID());
        }
        UUID id = CrewIndex.crewOf(p.getUUID());
        return id != null && CrewIndex.can(p.getUUID(), CrewRight.DOMAIN) ? DomainOwner.crew(id) : null;
    }

    public DomainResult create(ServerPlayer p, ServerLevel level, BlockPos pos, boolean crew) {
        if (!Guard.realPlayer(p)) {
            return fail("disabled");
        }
        DomainOwner owner = ownerFor(p, crew);
        if (owner == null) {
            return fail("no_crew_right");
        }
        DomainResult no = whyNotCreate(owner, level, pos);
        if (no != null) {
            return no;
        }
        note(add(owner, level, pos), p, "land_new", pos.getX() + ", " + pos.getZ());
        QuestEvents.fire(p, QuestEvent.DOMAIN_CREATED);
        return DomainResult.ok(crew ? "created_crew" : "created");
    }

    private Domain add(DomainOwner owner, ServerLevel level, BlockPos pos) {
        Domain d = new Domain(UUID.randomUUID(), owner, nameOf(owner), level.dimension(), pos, !of(owner).isEmpty(), now(), new CompoundTag());
        data.domains.put(d.id, d);
        changed(d, DomainEvent.Kind.CREATED);
        return d;
    }

    /** Le Domaine dont la Balise est à cet endroit. */
    public Optional<Domain> atBeacon(ServerLevel level, BlockPos pos) {
        Domain d = DomainIndex.at(level.dimension(), pos);
        return d != null && d.beacon.equals(pos) ? Optional.of(d) : Optional.empty();
    }

    /** La Balise ne se démonte qu'une fois les chunks achetés libérés : rien ne se perd par mégarde. */
    @Nullable
    public DomainResult whyNotRemove(ServerPlayer p, Domain d) {
        DomainResult no = refusal(p, d);
        if (no != null) {
            return no;
        }
        if (DomainAccess.relation(d, p.getUUID()) != Relation.OWNER) {
            return fail("captain_only");
        }
        return d.hasTenants() ? fail("plots_held") : d.bought.isEmpty() ? null : fail("release_first", d.bought.size());
    }

    public DomainResult remove(ServerPlayer p, Domain d) {
        DomainResult no = whyNotRemove(p, d);
        if (no != null) {
            return no;
        }
        keep(d, p.getGameProfile().getName());
        note(d, p, "land_gone", d.beacon.getX() + ", " + d.beacon.getZ());
        drop(d);
        return DomainResult.ok("removed");
    }

    /**
     * Le Domaine s'en va sans que son propriétaire l'ait demandé. Une copie est gardée. Si des Parcelles sont prises, leurs
     * chunks restent encore quatorze jours : leurs occupants sont prévenus.
     */
    void dissolve(Domain d, String by) {
        if (!d.closing) {
            backup(d, by);
        }
        if (d.closing || !d.hasTenants()) {
            drop(d);
            return;
        }
        d.closing = true;
        d.endsAt = 0;
        d.evictAt = data.clock + DomainUpkeep.EVICTION;
        DomainUpkeep.shrinkToPlots(d);
        DomainPlots.warnHolders(this, d);
        changed(d, DomainEvent.Kind.CHANGED);
    }

    private void drop(Domain d) {
        d.plots.values().stream().filter(Plot::held).toList().forEach(p -> DomainPlots.free(this, d, p));
        data.domains.remove(d.id);
        // un avant-poste devient principal quand il ne reste plus que lui
        List<Domain> left = of(d.owner);
        if (!left.isEmpty() && left.stream().allMatch(x -> x.outpost)) {
            left.get(0).outpost = false;
        }
        changed(d, DomainEvent.Kind.REMOVED);
    }

    // ---------------------------------------------------------------- s'étendre

    /** Première raison qui empêche d'acheter ces chunks ; {@code null} : possible. */
    @Nullable
    private DomainResult whyNotBuy(Domain d, Set<Long> chunks) {
        if (!DomainConfig.enabled() || data.locked) {
            return fail("disabled");
        }
        if (d.endsAt != 0 || d.closing) {
            return fail("ending");
        }
        if (d.suspended()) {
            return fail("upkeep_late");
        }
        if (chunks.isEmpty() || chunks.size() > BATCH_MAX) {
            return fail("bad_selection");
        }
        ServerLevel level = server.getLevel(d.dim);
        if (level == null) {
            return fail("gone");
        }
        if (chunksOf(d.owner) + chunks.size() > maxChunks(d.owner)) {
            return fail("too_big", maxChunks(d.owner));
        }
        Set<Long> after = d.chunks();
        after.addAll(chunks);
        if (!DomainRules.connected(after, d.beaconChunk())) {
            return fail("not_touching");
        }
        for (long c : chunks) {
            DomainResult r = DomainPlaces.whyNot(level, c, d.owner, d);
            if (r != null) {
                return r;
            }
        }
        return null;
    }

    /** @param expected prix montré au joueur : s'il a changé entre-temps, rien n'est acheté */
    public DomainResult buy(ServerPlayer p, Domain d, Collection<Long> wanted, long expected) {
        DomainResult no = refusal(p, d);
        Set<Long> chunks = new LinkedHashSet<>(wanted);
        if (no == null) {
            no = whyNotBuy(d, chunks);
        }
        if (no != null) {
            return no;
        }
        long total = price(d, chunks.size());
        if (total != expected) {
            return fail("price_changed");
        }
        if (!pay(d.owner, total, "extend", p.getGameProfile().getName())) {
            return fail(d.owner.crew() ? "vault_poor" : "too_poor");
        }
        int before = d.bought.size();
        for (long c : chunks) {
            d.bought.put(c, price(d, 1));
        }
        if (d.level(Upgrade.VEIL) > 0) {
            d.veiled.addAll(chunks);
        }
        note(d, p, "land_buy", chunks.size());
        d.paidUntil = before == 0 ? data.clock + UpkeepRules.WEEK
                : data.clock + UpkeepRules.rescale(d.paidUntil - data.clock, before, d.bought.size());
        changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("bought", chunks.size());
    }

    public long refundOf(Domain d, Collection<Long> chunks) {
        return chunks.stream().mapToLong(c -> DomainRules.refund(d.bought.getOrDefault(c, 0L), DomainConfig.refundShare())).sum();
    }

    public DomainResult release(ServerPlayer p, Domain d, Collection<Long> wanted) {
        DomainResult no = refusal(p, d);
        if (no != null) {
            return no;
        }
        Set<Long> chunks = new HashSet<>(wanted);
        if (chunks.isEmpty() || !d.bought.keySet().containsAll(chunks)) {
            return fail("bad_selection");
        }
        if (!DomainRules.canRelease(d.chunks(), chunks, d.beaconChunk())) {
            return fail("would_split");
        }
        if (chunks.stream().anyMatch(d::heldPlotIn)) {
            return fail("plots_held");
        }
        int before = d.bought.size();
        long back = refundOf(d, chunks) + (chunks.size() == before ? prepaid(d) : 0);
        if (!refund(d.owner, back, "release", p.getGameProfile().getName())) {
            return fail("refund_failed");
        }
        keep(d, p.getGameProfile().getName());
        note(d, p, "land_release", chunks.size());
        tellCaptain(p, d, "released", p.getGameProfile().getName(), chunks.size(), d.beacon.getX(), d.beacon.getZ());
        chunks.forEach(d.bought::remove);
        d.paidUntil = d.bought.isEmpty() ? 0 : data.clock + UpkeepRules.rescale(d.paidUntil - data.clock, before, d.bought.size());
        d.dropOutside();
        changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("released", chunks.size());
    }

    // ---------------------------------------------------------------- réglages

    public DomainResult setLevel(ServerPlayer p, Domain d, DomainAction action, AccessLevel level) {
        DomainResult no = refusal(p, d);
        if (no != null) {
            return no;
        }
        d.levels.put(action, level);
        note(d, p, "land_level", "@domain.ui.action." + action.id());
        changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("saved");
    }

    public DomainResult setVisible(ServerPlayer p, Domain d, boolean visible) {
        DomainResult no = refusal(p, d);
        if (no != null) {
            return no;
        }
        d.visible = visible;
        changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("saved");
    }

    /** @param days 0 : sans fin */
    public DomainResult grant(ServerPlayer p, Domain d, UUID player, String name, Set<DomainAction> actions, int days) {
        DomainResult no = refusal(p, d);
        if (no != null) {
            return no;
        }
        if (actions.isEmpty() || !Guard.between(days, 0, 365)) {
            return fail("bad_selection");
        }
        if (d.grants.size() >= GRANTS_MAX && !d.grants.containsKey(player)) {
            return fail("too_many_grants", GRANTS_MAX);
        }
        d.grants.put(player, new Domain.Grant(name, Set.copyOf(actions), days == 0 ? 0 : now() + days * 86_400_000L));
        note(d, p, "guest", name);
        changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("granted", name);
    }

    /** Change ce qu'un invité peut faire, sans toucher à sa durée. */
    public DomainResult setGrant(ServerPlayer p, Domain d, UUID player, Set<DomainAction> actions) {
        DomainResult no = refusal(p, d);
        if (no != null) {
            return no;
        }
        Domain.Grant g = d.grants.get(player);
        if (g == null || actions.isEmpty()) {
            return fail("bad_selection");
        }
        d.grants.put(player, new Domain.Grant(g.name(), Set.copyOf(actions), g.until()));
        changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("saved");
    }

    public DomainResult revoke(ServerPlayer p, Domain d, UUID player) {
        DomainResult no = refusal(p, d);
        if (no != null) {
            return no;
        }
        Domain.Grant g = d.grants.remove(player);
        if (g == null) {
            return fail("bad_selection");
        }
        note(d, p, "guest_gone", g.name());
        changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("revoked", g.name());
    }

    /** @param lock {@code null} : ouvre le verrou */
    public DomainResult setLock(ServerPlayer p, Domain d, Collection<BlockPos> container, @Nullable Domain.Lock lock) {
        if (container.isEmpty() || !container.stream().allMatch(x -> d.contains(ChunkPos.asLong(x.getX() >> 4, x.getZ() >> 4)))) {
            return fail("bad_selection");
        }
        DomainResult no = refusal(p, d);
        if (no != null) {
            no = no.key().equals("gone") ? no : whyNotOwnLock(p, d, container, lock);
        }
        if (no != null) {
            return no;
        }
        if (lock != null && d.locks.size() + container.size() > LOCKS_MAX) {
            return fail("too_many_locks", LOCKS_MAX);
        }
        container.forEach(x -> {
            if (lock == null) {
                d.locks.remove(x.asLong());
            } else {
                d.locks.put(x.asLong(), lock);
            }
        });
        changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok(lock == null ? "unlocked" : "locked");
    }

    /** Sans gérer le Domaine, un membre verrouille à son seul nom un coffre qu'il ouvre déjà, et rouvre les siens. */
    @Nullable
    private static DomainResult whyNotOwnLock(ServerPlayer p, Domain d, Collection<BlockPos> container, @Nullable Domain.Lock lock) {
        UUID me = p.getUUID();
        Relation r = DomainAccess.relation(d, me);
        if (r != Relation.MEMBER && r != Relation.OWNER) {
            return fail("no_right");
        }
        for (BlockPos at : container) {
            Domain.Lock now = d.locks.get(at.asLong());
            if (now != null ? !me.equals(now.player()) : lock == null) {
                return fail("lock_other");
            }
            if (d.tenancy(at) != null || !DomainAccess.allows(d, me, DomainAction.CONTAINER, at)) {
                return fail("no_right");
            }
        }
        if (lock != null && !me.equals(lock.player())) {
            return fail("lock_self");
        }
        long mine = d.locks.values().stream().filter(x -> me.equals(x.player())).count();
        return lock != null && mine + container.size() > OWN_LOCKS_MAX ? fail("too_many_locks", OWN_LOCKS_MAX) : null;
    }

    /** Le bloc verrouillé n'est plus là : le verrou part avec lui. */
    public void lockGone(Domain d, BlockPos pos) {
        if (d.locks.remove(pos.asLong()) != null) {
            changed(d, DomainEvent.Kind.CHANGED);
        }
    }

    /** Verrous dont le bloc a disparu sans être cassé par un joueur. Seulement là où le monde est chargé. */
    private void pruneLocks(Domain d) {
        ServerLevel level = server.getLevel(d.dim);
        if (level != null && !d.locks.isEmpty() && d.locks.keySet().removeIf(l -> level.isLoaded(BlockPos.of(l)) && level.getBlockEntity(BlockPos.of(l)) == null)) {
            data.setDirty();
        }
    }

    /** Nom libre du Domaine ; vide : on revient au nom de son propriétaire. */
    public DomainResult rename(ServerPlayer p, Domain d, String name) {
        DomainResult no = refusal(p, d);
        if (no != null) {
            return no;
        }
        String clean = name.replaceAll("[\\p{Cntrl}\\p{Cf}§]", "").strip().replaceAll("\\s+", " ");
        clean = clean.substring(0, Math.min(NAME_MAX, clean.length())).strip();
        if (CrewNames.forbidden(clean, CrewConfig.forbidden())) {
            return fail("name_forbidden");
        }
        if (clean.equals(d.name)) {
            return DomainResult.ok("saved");
        }
        d.name = clean;
        note(d, p, "land_name", clean.isEmpty() ? d.ownerName : clean);
        changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("saved");
    }

    /** Le Capitaine rend un Domaine de l'Équipage à l'un de ses membres. */
    public DomainResult giveBack(ServerPlayer p, Domain d, UUID member) {
        DomainResult no = refusal(p, d);
        if (no != null) {
            return no;
        }
        if (!d.owner.crew() || DomainAccess.relation(d, p.getUUID()) != Relation.OWNER) {
            return fail("captain_only");
        }
        String name = CrewService.get(server).byId(d.owner.id()).flatMap(c -> c.member(member)).map(m -> m.name()).orElse(null);
        if (name == null) {
            return fail("unknown_player");
        }
        if (d.closing || d.endsAt != 0) {
            return fail("ending");
        }
        DomainOwner to = DomainOwner.player(member);
        if (of(to).size() >= maxDomains(to)) {
            return fail("too_many_theirs", maxDomains(to));
        }
        if (chunksOf(to) + d.size() > maxChunks(to)) {
            return fail("too_big_theirs", maxChunks(to));
        }
        note(d, p, "land_back", name);
        giveTo(d, to);
        if (!member.equals(p.getUUID())) {
            mail(member, "given_back", d.beacon.getX(), d.beacon.getZ());
        }
        return DomainResult.ok("given_back", name);
    }

    /** « Apporter mon Domaine » : le Domaine personnel devient celui de l'Équipage, chunks achetés compris. */
    public DomainResult bringToCrew(ServerPlayer p, Domain d) {
        DomainResult no = refusal(p, d);
        if (no != null) {
            return no;
        }
        DomainOwner crew = d.owner.crew() ? null : ownerFor(p, true);
        if (crew == null) {
            return fail("no_crew_right");
        }
        if (of(crew).size() >= maxDomains(crew)) {
            return fail("too_many_crew", maxDomains(crew));
        }
        if (chunksOf(crew) + d.size() > maxChunks(crew)) {
            return fail("too_big", maxChunks(crew));
        }
        giveTo(d, crew);
        d.broughtBy = p.getUUID();
        d.broughtName = p.getGameProfile().getName();
        data.setDirty();
        note(d, p, "land_bring", d.beacon.getX() + ", " + d.beacon.getZ());
        return DomainResult.ok("brought");
    }

    private void giveTo(Domain d, DomainOwner owner) {
        d.outpost = !of(owner).isEmpty();
        d.owner = owner;
        d.ownerName = nameOf(owner);
        d.endsAt = 0;
        d.broughtBy = null;
        d.broughtName = "";
        d.locks.clear();
        d.resetLevels();
        changed(d, DomainEvent.Kind.CHANGED);
    }

    // ---------------------------------------------------------------- vie des Équipages

    void onCrewEvent(CrewEvent e) {
        DomainOwner owner = DomainOwner.crew(e.crew().id());
        List<Domain> domains = of(owner);
        if (e.kind() == CrewEvent.Kind.DISSOLVED) {
            DomainOwner captain = DomainOwner.player(e.crew().captain().id());
            for (Domain d : domains) {
                boolean fits = of(captain).size() < maxDomains(captain) && chunksOf(captain) + d.size() <= maxChunks(captain);
                giveTo(d, captain);
                if (!fits) {
                    d.endsAt = data.clock + DomainConfig.orphanMillis();
                    data.setDirty();
                    mail(captain.id(), "orphan", DomainConfig.orphanMillis() / 86_400_000L, d.beacon.getX(), d.beacon.getZ());
                }
            }
            return;
        }
        if ((e.kind() == CrewEvent.Kind.LEFT || e.kind() == CrewEvent.Kind.JOINED) && e.player() != null) {
            // une invitation d'avant ne survit ni à l'arrivée ni au départ : le rang a pris, ou perdu, sa place
            for (Domain d : domains) {
                if (d.grants.remove(e.player()) != null | d.locks.values().removeIf(l -> e.kind() == CrewEvent.Kind.LEFT && e.player().equals(l.player()))) {
                    changed(d, DomainEvent.Kind.CHANGED);
                }
            }
        }
        if (e.kind() == CrewEvent.Kind.LEFT && e.player() != null) {
            domains.forEach(d -> d.chunks().forEach(c -> data.returns.add(new DomainData.Return(e.player(), d.dim.location(), c))));
            data.setDirty();
        }
        for (Domain d : domains) {
            if (!d.ownerName.equals(e.crew().name())) {
                d.ownerName = e.crew().name();
                changed(d, DomainEvent.Kind.CHANGED);
            }
        }
    }

    void returnLater(@Nullable UUID player, Domain d, Collection<Long> chunks) {
        if (player != null) {
            chunks.forEach(c -> data.returns.add(new DomainData.Return(player, d.dim.location(), c)));
            data.setDirty();
        }
    }

    /** Un chunk par tick : les blocs protégés d'un membre parti lui reviennent par le Relais postal (E5.5). */
    void returnBlocks() {
        DomainData.Return r = data.returns.poll();
        if (r == null) {
            return;
        }
        data.setDirty();
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, r.dim()));
        Domain d = level == null ? null : DomainIndex.at(level.dimension(), ChunkPos.getX(r.chunk()), ChunkPos.getZ(r.chunk()));
        if (d == null) {
            return; // terre libérée : ses blocs sont à sa portée
        }
        Relation relation = DomainAccess.relation(d, r.player());
        boolean home = relation == Relation.MEMBER || relation == Relation.OWNER; // revenu entre-temps
        List<ItemStack> items = ProtectedBlock.collect(level, level.getChunk(ChunkPos.getX(r.chunk()), ChunkPos.getZ(r.chunk())), r.player(),
                pos -> !(home && d.tenancy(pos) == null) && !DomainAccess.allows(d, r.player(), DomainAction.BUILD, pos));
        if (!items.isEmpty()) {
            MailService.get(server).deliver(r.player(), Mail.create(MailKind.SYSTEM, Texts.tr("domain.mail.sender").getString(),
                    Texts.tr("domain.mail.returned", d.ownerName), "", items, 0));
        }
    }

    void onLogin(ServerPlayer p) {
        String name = p.getGameProfile().getName();
        for (Domain d : of(DomainOwner.player(p.getUUID()))) {
            if (!d.ownerName.equals(name)) {
                d.ownerName = name;
                changed(d, DomainEvent.Kind.CHANGED);
            }
        }
        Long left = data.left.remove(p.getUUID());
        if (left == null) {
            return;
        }
        data.setDirty();
        for (Domain d : homesOf(p.getUUID())) {
            List<String> names = d.visits.stream().filter(v -> v.at() > left).map(Domain.Visit::name).distinct().toList();
            if (!names.isEmpty() && d.active(Upgrade.WATCH) >= 2) {
                int more = names.size() - 5;
                String some = String.join(", ", names.subList(0, Math.min(5, names.size())));
                p.sendSystemMessage(Texts.tr(more > 0 ? "domain.notice.visits_more" : "domain.notice.visits", title(d), some, more).withStyle(net.minecraft.ChatFormatting.GOLD));
            }
        }
    }

    /** Depuis quand il est parti : les passages notés ensuite lui seront dits à son retour. */
    void onLogout(ServerPlayer p) {
        if (Guard.realPlayer(p) && homesOf(p.getUUID()).stream().anyMatch(d -> d.level(Upgrade.WATCH) >= 2)) {
            data.left.put(p.getUUID(), now());
            data.setDirty();
        }
    }

    /** Une fois par minute de serveur : entretien, baux, fins de sursis, vieilles copies, autorisations passées. */
    void tick() {
        pass(60_000);
    }

    /** Fait passer ce temps, par journées au plus : chaque échéance tombe à son heure. */
    public void pass(long millis) {
        for (long left = millis; left > 0; left -= UpkeepRules.DAY) {
            data.clock += Math.min(left, UpkeepRules.DAY);
            step();
        }
    }

    private void step() {
        data.setDirty();
        DomainWatch.prune();
        long now = now();
        for (Domain d : new ArrayList<>(data.domains.values())) {
            if (d.grants.values().removeIf(g -> g.until() != 0 && g.until() <= now)) {
                data.setDirty();
            }
            pruneLocks(d);
            DomainPlots.tick(this, d);
            if (d.closing) {
                if (!d.hasTenants() || d.evictAt <= data.clock) {
                    drop(d);
                }
                continue;
            }
            DomainUpkeep.tick(this, d);
            if (d.endsAt == 0 || !data.domains.containsKey(d.id)) {
                continue;
            }
            if (of(d.owner).size() <= maxDomains(d.owner) && chunksOf(d.owner) <= maxChunks(d.owner)) {
                d.endsAt = 0;
                data.setDirty();
            } else if (d.endsAt <= data.clock) {
                mailManagers(d, "ended", d.beacon.getX(), d.beacon.getZ());
                dissolve(d, "orphan");
            }
        }
        if (data.backups.values().removeIf(b -> b.at() + DomainConfig.backupMillis() <= now)) {
            data.setDirty();
        }
    }

    // ---------------------------------------------------------------- staff

    /** Copie avant un geste d'un joueur : la plus ancienne des dernières vingt-quatre heures reste, elle en sait le plus. */
    private void keep(Domain d, String by) {
        DomainData.Backup last = data.backups.get(d.id);
        if (last == null || now() - last.at() > 86_400_000L) {
            backup(d, by);
        }
    }

    private void backup(Domain d, String by) {
        data.backups.put(d.id, new DomainData.Backup(d.save(), now(), by));
        data.setDirty();
    }

    /** Copies rétablissables, de la plus récente à la plus ancienne : identifiant et texte. */
    public Map<UUID, String> backups() {
        Map<UUID, String> m = new LinkedHashMap<>();
        List<DomainData.Backup> l = new ArrayList<>(data.backups.values());
        Collections.reverse(l);
        for (DomainData.Backup b : l) {
            BlockPos at = BlockPos.of(b.domain().getLong("beacon"));
            m.put(b.domain().getUUID("id"), b.domain().getString("ownerName") + " " + b.domain().getString("dim") + " " + at.getX() + " " + at.getZ());
        }
        return m;
    }

    /** Avec des Parcelles prises, une seconde demande n'attend plus les quatorze jours. */
    public DomainResult staffRelease(Domain d, String by) {
        if (!d.closing) {
            mailManagers(d, "staff_release", d.beacon.getX(), d.beacon.getZ());
        }
        dissolve(d, by);
        return DomainResult.ok(data.domains.containsKey(d.id) ? "staff_closing" : "staff_released", d.ownerName);
    }

    public DomainResult staffRestore(UUID id) {
        DomainData.Backup b = data.backups.get(id);
        Domain d = b == null ? null : Domain.load(b.domain());
        if (d == null) {
            return fail("no_backup");
        }
        Domain live = data.domains.get(id);
        for (long c : d.chunks()) {
            Domain there = DomainIndex.at(d.dim, ChunkPos.getX(c), ChunkPos.getZ(c));
            if (there != null && there != live) {
                return fail("restore_taken");
            }
        }
        if (d.owner.crew() && CrewService.get(server).byId(d.owner.id()).isEmpty()) {
            return fail("restore_no_crew");
        }
        // une caution déjà rendue ne revient pas ; chacun a une semaine devant lui
        d.plots.values().forEach(x -> x.held = 0);
        if (live != null) {
            d.plots.putAll(live.plots);
        }
        long week = data.clock + UpkeepRules.WEEK;
        d.plots.values().forEach(x -> {
            x.paidUntil = Math.max(x.paidUntil, week);
            x.leaseEnd = Math.max(x.leaseEnd, week);
        });
        d.paidUntil = d.bought.isEmpty() ? 0 : Math.max(d.paidUntil, week);
        d.stage = UpkeepRules.Stage.PAID;
        d.lastSeen = data.clock;
        d.closing = false;
        d.evictAt = 0;
        d.endsAt = 0;
        data.backups.remove(id);
        data.domains.put(d.id, d);
        changed(d, DomainEvent.Kind.CREATED);
        mailManagers(d, "staff_restore", d.beacon.getX(), d.beacon.getZ());
        return DomainResult.ok("staff_restored", d.ownerName);
    }

    public DomainResult staffTransfer(Domain d, DomainOwner owner) {
        giveTo(d, owner);
        return DomainResult.ok("staff_transferred", d.ownerName);
    }

    /** Crée un Domaine sans payer ni regarder les plafonds ; les lieux réservés restent refusés. */
    public DomainResult staffGive(DomainOwner owner, ServerLevel level, BlockPos pos) {
        for (long c : DomainRules.core(pos.getX() >> 4, pos.getZ() >> 4)) {
            DomainResult r = DomainPlaces.whyNot(level, c, owner, null);
            if (r != null) {
                return r;
            }
        }
        Domain d = add(owner, level, pos);
        return DomainResult.ok("staff_given", d.ownerName);
    }

    /** @param chunks négatif : revient à la règle commune */
    public void staffLimit(DomainOwner owner, int chunks) {
        if (chunks < 0) {
            data.limits.remove(owner.id());
        } else {
            data.limits.put(owner.id(), chunks);
        }
        data.setDirty();
    }

    public void staffUnlock() {
        data.locked = false;
        data.setDirty();
        rebuildIndex();
    }

    /** Efface tout, pour les essais. */
    public void clearForTest() {
        data.domains.clear();
        data.backups.clear();
        data.limits.clear();
        data.returns.clear();
        data.left.clear();
        data.clock = 0;
        data.locked = false;
        rebuildIndex();
    }

    /** Relit les données telles qu'elles seraient après un redémarrage, pour les essais. */
    public void reloadForTest() {
        DomainData copy = DomainData.load(data.save(new CompoundTag()));
        data.domains.clear();
        data.domains.putAll(copy.domains);
        data.clock = copy.clock;
        rebuildIndex();
    }

    /** Texte d'entrée : « Domaine de X », ou le nom choisi suivi de son propriétaire. */
    public static Component title(Domain d) {
        if (!d.name.isEmpty()) {
            return Texts.tr("domain.title.named", d.name, d.ownerName);
        }
        return Texts.tr(d.outpost ? "domain.title.outpost" : d.owner.crew() ? "domain.title.crew" : "domain.title.player", d.ownerName);
    }
}
