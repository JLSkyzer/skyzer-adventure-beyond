package fr.eriniumgroup.skyzer.chronicles;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.model.ChronicleDefinitions;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.objective.Objective;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveKeys;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveType;
import fr.eriniumgroup.skyzer.chronicles.progress.ChroniclesData;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestProgress;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestRules;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestStatus;
import fr.eriniumgroup.skyzer.chronicles.reward.ChoiceReward;
import fr.eriniumgroup.skyzer.chronicles.team.TeamResolvers;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.economy.reward.EclatsReward;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import fr.eriniumgroup.skyzer.economy.reward.RewardGranter;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import javax.annotation.Nullable;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

/**
 * Progression des Chroniques, côté serveur : par équipe pour l'avancement, par joueur pour les réclamations (§10.1).
 * Avec {@code chronicles.enabled = false}, rien n'avance et rien n'est effacé.
 */
public final class ChroniclesService {

    /** Réaction aux changements (livre ouvert, toast) ; appelée après que toutes les données sont à jour. */
    public interface Listener {
        default void changed(MinecraftServer server, UUID teamKey, Set<String> quests) {}

        default void completed(MinecraftServer server, UUID teamKey, Quest quest) {}

        /** Ce joueur vient de changer d'équipe. */
        default void teamChanged(MinecraftServer server, UUID player) {}
    }

    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();
    private static ChroniclesService instance;
    private static volatile Clock clock = Clock.systemUTC();

    /** Vues gardées : au-delà, celle de l'équipe restée le plus longtemps sans rien faire est refaite au besoin. */
    private static final int VIEWS = 256;

    private final MinecraftServer server;
    private final Map<UUID, TeamView> views = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, TeamView> eldest) {
            return size() > VIEWS;
        }
    };
    private final Map<UUID, Paid> paid = new HashMap<>();

    /** Quêtes déjà réclamées par un joueur, toutes équipes confondues, tirées de {@code claims} quand il comptait {@code size} lignes. */
    private static final class Paid {
        final Map<String, Integer> claims;
        final Set<String> quests = new HashSet<>();
        int size;

        Paid(Map<String, Integer> claims) {
            this.claims = claims;
            this.size = claims.size();
            claims.forEach((key, n) -> {
                if (n > 0) {
                    int at = key.indexOf('@');
                    quests.add(at < 0 ? key : key.substring(0, at));
                }
            });
        }
    }

    private ChroniclesService(MinecraftServer server) {
        this.server = server;
    }

    public static synchronized ChroniclesService get(MinecraftServer server) {
        if (instance == null || instance.server != server) {
            instance = new ChroniclesService(server);
        }
        return instance;
    }

    public static synchronized void clear() {
        instance = null;
    }

    public static void addListener(Listener l) {
        LISTENERS.add(l);
    }

    public static void setClockForTest(Clock c) {
        clock = c;
    }

    public long now() {
        return clock.millis();
    }

    public ChroniclesData data() {
        return SkyzerData.get(server, "chronicles", ChroniclesData::load, ChroniclesData::new);
    }

    private static ChronicleDefinitions defs() {
        return ChronicleRepository.get().definitions();
    }

    public UUID teamOf(UUID player) {
        return TeamResolvers.active().teamOf(player);
    }

    // ---------------------------------------------------------------- lecture

    private TeamView view(UUID team) {
        ChronicleDefinitions defs = defs();
        TeamView v = views.get(team);
        if (v == null || v.defs != defs) {
            v = new TeamView(defs);
            for (Quest q : defs.quests().values()) {
                v.refresh(q, teamProgress(team, q.id()), statusOfTeam(team, q));
            }
            views.put(team, v);
        }
        return v;
    }

    /** L'état de cette quête vient de changer ; une première fin ouvre aussi la suite. */
    private void refreshView(UUID team, Quest q, boolean next) {
        TeamView v = views.get(team);
        if (v == null || q == null || v.defs != defs()) {
            return;
        }
        v.refresh(q, teamProgress(team, q.id()), statusOfTeam(team, q));
        if (next) {
            defs().dependants(q.id()).forEach(x -> v.refresh(x, teamProgress(team, x.id()), statusOfTeam(team, x)));
        }
    }

    /** Quêtes que l'équipe peut faire avancer par un objectif de ce type (certaines attendent peut-être encore leur délai). */
    public Set<String> open(UUID team, ObjectiveType type) {
        return view(team).open(type);
    }

    /** Quêtes à refaire dont un objectif d'état attend de redevenir faux. */
    public Set<String> holding(UUID team) {
        return view(team).holding;
    }

    /** Les compteurs rendus suivent toujours l'ordre actuel des objectifs. */
    @Nullable
    private QuestProgress teamProgress(UUID team, String questId) {
        Map<String, QuestProgress> quests = data().teams.get(team);
        QuestProgress p = quests == null ? null : quests.get(questId);
        Quest q = p == null ? null : defs().quests().get(questId);
        if (q != null) {
            align(p, q);
        }
        return p;
    }

    private void align(QuestProgress p, Quest q) {
        if (p.align(defs().objectiveKeys(q))) {
            data().setDirty();
        }
    }

    private QuestProgress progressOrCreate(UUID team, Quest q) {
        QuestProgress p = data().teams.computeIfAbsent(team, k -> new LinkedHashMap<>())
                .computeIfAbsent(q.id(), k -> new QuestProgress());
        align(p, q);
        return p;
    }

    /** Vrai si cet objectif d'état attend de redevenir faux avant de recompter. */
    public boolean held(UUID team, String questId, int objective) {
        QuestProgress p = teamProgress(team, questId);
        return p != null && p.held(objective);
    }

    public void release(UUID team, String questId, int objective) {
        QuestProgress p = teamProgress(team, questId);
        if (p != null && p.release(objective)) {
            data().setDirty();
            refreshView(team, defs().quests().get(questId), false);
        }
    }

    /** Avant d'écrire une quête dont des objectifs changent de clé : les compteurs de chaque équipe suivent. */
    public void renameObjectives(String questId, Map<String, String> oldToNew) {
        if (oldToNew.isEmpty()) {
            return;
        }
        for (UUID team : List.copyOf(data().teams.keySet())) {
            QuestProgress p = teamProgress(team, questId);
            if (p != null) {
                p.rename(oldToNew);
                data().setDirty();
            }
        }
    }

    /**
     * Après un chargement ou une modification des définitions : les quêtes actives dont tous les objectifs sont déjà
     * atteints se terminent (aucun événement ne viendrait le faire).
     */
    public void reevaluate() {
        reevaluate(defs().quests().keySet());
    }

    /** Ces seules quêtes ont changé depuis {@code before} : les vues suivent sans être refaites. */
    public void edited(ChronicleDefinitions before, Collection<String> touched) {
        ChronicleDefinitions defs = defs();
        views.forEach((team, v) -> {
            if (v.defs == before) {
                v.defs = defs;
                for (String id : touched) {
                    v.forget(id);
                    Quest q = defs.quests().get(id);
                    if (q != null) {
                        v.refresh(q, teamProgress(team, id), statusOfTeam(team, q));
                    }
                }
            }
        });
        reevaluate(touched);
    }

    /** Comme {@link #reevaluate()}, pour ces seules quêtes et ce qu'elles débloquent. */
    public void reevaluate(Collection<String> touched) {
        if (!ChroniclesConfig.enabled()) {
            return;
        }
        for (UUID team : List.copyOf(data().teams.keySet())) {
            Set<String> changed = new LinkedHashSet<>();
            List<Quest> done = new ArrayList<>();
            // seule une quête commencée peut se terminer : on parcourt la plus courte des deux listes
            Map<String, QuestProgress> started = data().teams.get(team);
            Deque<String> todo = new ArrayDeque<>(touched.size() > started.size() ? started.keySet() : touched);
            while (!todo.isEmpty()) {
                Quest q = defs().quests().get(todo.poll());
                QuestProgress p = q == null ? null : teamProgress(team, q.id());
                if (p != null && !p.complete && statusOfTeam(team, q).active() && QuestRules.objectivesDone(q, p)) {
                    completeIfDone(team, q, done);
                    changed.add(q.id());
                    defs().dependants(q.id()).forEach(x -> todo.add(x.id()));
                }
            }
            publish(team, changed, done);
        }
    }

    @Nullable
    public QuestProgress progress(UUID player, String questId) {
        return teamProgress(teamOf(player), questId);
    }

    @Nullable
    public QuestProgress progressOfTeam(UUID team, String questId) {
        return teamProgress(team, questId);
    }

    public int completions(UUID team, String questId) {
        QuestProgress p = teamProgress(team, questId);
        return p == null ? 0 : p.completions;
    }

    /** Une dépendance illisible, supprimée ou en brouillon garde la suite verrouillée pour qui ne l'a pas déjà finie. */
    public QuestStatus statusOfTeam(UUID team, Quest q) {
        return QuestRules.status(q, teamProgress(team, q.id()), d -> completions(team, d) > 0, now());
    }

    public QuestStatus status(UUID player, String questId) {
        Quest q = defs().quests().get(questId);
        return q == null ? QuestStatus.HIDDEN : statusOfTeam(teamOf(player), q);
    }

    /** Vrai si une quête active de l'équipe attend un objectif de ce type. */
    public boolean hasActive(UUID team, ObjectiveType type) {
        Map<String, Quest> quests = defs().quests();
        return open(team, type).stream().anyMatch(id -> statusOfTeam(team, quests.get(id)).active());
    }

    public int currentAct(UUID player) {
        UUID team = teamOf(player);
        Integer forced = data().actOverride.get(team);
        if (forced != null) {
            return forced;
        }
        int act = QuestRules.actOf(view(team).finished.stream().map(defs().quests()::get).toList());
        Map<UUID, Integer> reached = data().reachedAct;
        if (!reached.isEmpty()) {
            for (UUID member : TeamResolvers.active().members(team)) {
                act = Math.max(act, reached.getOrDefault(member, 1));
            }
        }
        return act;
    }

    /** Le joueur a mis les pieds dans un monde de cet Acte : il l'ouvre pour toute son équipe, sans retour en arrière. */
    public void reachAct(ServerPlayer p, int act) {
        int kept = Math.min(3, act);
        if (kept <= data().reachedAct.getOrDefault(p.getUUID(), 1)) {
            return;
        }
        int before = currentAct(p.getUUID());
        data().reachedAct.put(p.getUUID(), kept);
        data().setDirty();
        int now = currentAct(p.getUUID());
        if (now > before) {
            UUID team = teamOf(p.getUUID());
            for (ServerPlayer m : TeamResolvers.active().onlineMembers(server, team)) {
                m.sendSystemMessage(Texts.tr("chronicles.act.reached", now, Texts.tr("chronicles.act.reached." + now)));
            }
            notifyChanged(team, Set.of());
        }
    }

    /** {@code 0} retire l'Acte imposé. */
    public void setActOverride(UUID player, int act) {
        UUID team = teamOf(player);
        if (act <= 0) {
            data().actOverride.remove(team);
        } else {
            data().actOverride.put(team, Math.min(3, act));
        }
        data().setDirty();
        notifyChanged(team, Set.of());
    }

    // ---------------------------------------------------------------- progression

    /** Les quêtes à répéter dont le délai est passé repartent de zéro avant d'avancer. */
    private boolean restartIfDue(UUID team, Quest q) {
        QuestProgress p = teamProgress(team, q.id());
        if (p != null && QuestRules.shouldRestart(q, p, now())) {
            p.restart();
            data().setDirty();
            refreshView(team, q, false);
            return true;
        }
        return false;
    }

    /**
     * Un événement du joueur (kill, craft…) fait avancer les quêtes actives de son équipe. {@code target} : ce qu'il vise
     * ({@link ObjectiveKeys#exactTarget}), pour ne regarder que les quêtes concernées ; {@code null} : toutes celles de ce type.
     */
    public void addProgress(ServerPlayer actor, ObjectiveType type, @Nullable Object target, Predicate<Objective> matches, long delta) {
        if (!ChroniclesConfig.enabled() || delta == 0 || !Guard.realPlayer(actor)) {
            return;
        }
        UUID team = teamOf(actor.getUUID());
        Collection<Quest> candidates = target != null ? defs().candidates(type, target)
                : open(team, type).stream().map(defs().quests()::get).toList();
        // la liste des quêtes éligibles est figée avant toute écriture : un même événement n'avance pas la suite débloquée
        List<Quest> eligible = new ArrayList<>();
        for (Quest q : candidates) {
            if (concerns(q, type, matches) && statusOfTeam(team, q).active()) {
                eligible.add(q);
            }
        }
        if (eligible.isEmpty()) {
            return;
        }
        Set<String> changed = new LinkedHashSet<>();
        List<Quest> done = new ArrayList<>();
        for (Quest q : eligible) {
            boolean touched = false;
            for (int i = 0; i < q.objectives().size(); i++) {
                Objective o = q.objectives().get(i);
                if (o.type() != type || !matches.test(o)) {
                    continue;
                }
                if (held(team, q.id(), i)) {
                    // un progrès obtenu à nouveau est un vrai passage de faux à vrai ; une visite qui dure, non
                    if (type != ObjectiveType.ADVANCEMENT) {
                        continue;
                    }
                    release(team, q.id(), i);
                }
                restartIfDue(team, q);
                QuestProgress p = progressOrCreate(team, q);
                long next = QuestRules.add(p.counters[i], delta, o.required());
                if (next != p.counters[i]) {
                    p.counters[i] = next;
                    touched = true;
                }
            }
            if (touched) {
                changed.add(q.id());
                completeIfDone(team, q, done);
            }
        }
        publish(team, changed, done);
    }

    private static boolean concerns(Quest q, ObjectiveType type, Predicate<Objective> matches) {
        for (Objective o : q.objectives()) {
            if (o.type() == type && matches.test(o)) {
                return true;
            }
        }
        return false;
    }

    /** Valeur absolue (possession, niveau, progrès), bornée à la cible ; sans effet si la quête n'est pas active. */
    public void setProgress(UUID teamKey, String questId, int objective, long value) {
        Quest q = defs().quests().get(questId);
        if (!ChroniclesConfig.enabled() || q == null || objective < 0 || objective >= q.objectives().size()
                || !statusOfTeam(teamKey, q).active()) {
            return;
        }
        long bounded = Math.max(0, Math.min(q.objectives().get(objective).required(), value));
        if (held(teamKey, questId, objective)) {
            if (bounded >= q.objectives().get(objective).required()) {
                return;
            }
            release(teamKey, questId, objective);
        }
        restartIfDue(teamKey, q);
        QuestProgress current = teamProgress(teamKey, questId);
        if (bounded == (current == null ? 0 : current.counter(objective))) {
            return;
        }
        progressOrCreate(teamKey, q).counters[objective] = bounded;
        List<Quest> done = new ArrayList<>();
        completeIfDone(teamKey, q, done);
        publish(teamKey, new LinkedHashSet<>(List.of(questId)), done);
    }

    /** Objectifs de type {@code command} seulement ; {@code objective} = identifiant ou rang, ou {@code null} (tous). */
    public boolean completeCommandObjective(ServerPlayer p, String questId, @Nullable String objective) {
        Quest q = defs().quests().get(questId);
        if (!ChroniclesConfig.enabled() || q == null || !Guard.realPlayer(p)) {
            return false;
        }
        UUID team = teamOf(p.getUUID());
        if (!statusOfTeam(team, q).active()) {
            return false;
        }
        boolean touched = false;
        for (int i = 0; i < q.objectives().size(); i++) {
            Objective o = q.objectives().get(i);
            boolean target = objective == null || o.id().map(objective::equals).orElse(false) || objective.equals(String.valueOf(i));
            if (o.type() == ObjectiveType.COMMAND && target) {
                restartIfDue(team, q);
                progressOrCreate(team, q).counters[i] = o.required();
                touched = true;
            }
        }
        if (touched) {
            List<Quest> done = new ArrayList<>();
            completeIfDone(team, q, done);
            publish(team, new LinkedHashSet<>(List.of(questId)), done);
        }
        return touched;
    }

    /** Termine toute la quête (staff), même verrouillée. */
    public boolean forceComplete(UUID player, String questId) {
        Quest q = defs().quests().get(questId);
        if (!ChroniclesConfig.enabled() || q == null || q.draft()) {
            return false;
        }
        UUID team = teamOf(player);
        QuestProgress existing = teamProgress(team, questId);
        if (existing != null && existing.complete) {
            if (!q.repeatable()) {
                return false;
            }
            existing.restart();
        }
        QuestProgress p = progressOrCreate(team, q);
        for (int i = 0; i < q.objectives().size(); i++) {
            p.counters[i] = q.objectives().get(i).required();
        }
        List<Quest> done = new ArrayList<>();
        completeIfDone(team, q, done);
        publish(team, new LinkedHashSet<>(List.of(questId)), done);
        return true;
    }

    /**
     * Remet à zéro la progression de l'équipe ({@code null} = toute) et, pour ses membres, les seules réclamations
     * faites sur cette progression : celles obtenues dans une autre équipe restent.
     */
    public void reset(UUID player, @Nullable String questId) {
        UUID team = teamOf(player);
        ChroniclesData d = data();
        Map<String, QuestProgress> quests = d.teams.getOrDefault(team, Map.of());
        Set<String> ids = new LinkedHashSet<>(questId == null ? quests.keySet() : Set.of(questId));
        // une réclamation sans équipe (ancienne sauvegarde) ne tombe que si cette équipe avait bien fini la quête
        Set<String> completed = new LinkedHashSet<>(ids);
        completed.removeIf(id -> !quests.containsKey(id) || quests.get(id).completions <= 0);
        Set<UUID> members = new LinkedHashSet<>(TeamResolvers.active().members(team));
        members.add(player);
        for (UUID member : members) {
            Map<String, Integer> base = d.baseline.get(member);
            if (base != null) {
                ids.forEach(id -> base.remove(claimKey(id, team)));
            }
            Map<String, Integer> claims = d.claimed.get(member);
            paid.remove(member);
            if (claims == null) {
                continue;
            }
            for (String id : ids) {
                boolean removed = claims.remove(claimKey(id, team)) != null;
                if (completed.contains(id)) {
                    removed |= claims.remove(id) != null;
                }
                if (removed && d.claimedAt.containsKey(member)) {
                    d.claimedAt.get(member).remove(id);
                }
            }
        }
        if (d.teams.containsKey(team)) {
            d.teams.get(team).keySet().removeAll(ids);
        }
        views.remove(team);
        d.setDirty();
        notifyChanged(team, ids);
    }

    private void completeIfDone(UUID team, Quest q, List<Quest> done) {
        QuestProgress p = progressOrCreate(team, q);
        if (!p.complete && QuestRules.objectivesDone(q, p)) {
            p.complete = true;
            p.completions++;
            p.lastCompletedAt = now();
            for (int i = 0; i < q.objectives().size(); i++) {
                if (ObjectiveKeys.isState(q.objectives().get(i))) {
                    p.hold(i);
                }
            }
            done.add(q);
            refreshView(team, q, true);
        }
        data().setDirty();
    }

    private void publish(UUID team, Set<String> changed, List<Quest> done) {
        if (changed.isEmpty()) {
            return;
        }
        data().setDirty();
        for (Quest q : done) {
            LISTENERS.forEach(l -> l.completed(server, team, q));
        }
        notifyChanged(team, changed);
    }

    private void notifyChanged(UUID team, Set<String> quests) {
        LISTENERS.forEach(l -> l.changed(server, team, quests));
    }

    // ---------------------------------------------------------------- réclamations

    private static String claimKey(String quest, UUID team) {
        return quest + "@" + team;
    }

    /**
     * Répétable : les réclamations se comptent par (joueur, équipe, quête), comme les complétions. Sinon la quête ne se
     * réclame qu'une fois par joueur, quelle que soit l'équipe.
     */
    private boolean alreadyClaimed(UUID player, Quest q, UUID team, int completions) {
        if (baseline(player, q.id(), team) >= completions) {
            return true;
        }
        Map<String, Integer> claims = data().claimed.get(player);
        if (claims == null) {
            return false;
        }
        if (!q.repeatable()) {
            return paid(player, claims).quests.contains(q.id());
        }
        Integer legacy = claims.remove(q.id());
        if (legacy != null) {
            claims.putIfAbsent(claimKey(q.id(), team), legacy);
            data().setDirty();
        }
        return claims.getOrDefault(claimKey(q.id(), team), 0) >= completions;
    }

    private Paid paid(UUID player, Map<String, Integer> claims) {
        Paid known = paid.get(player);
        if (known == null || known.claims != claims || known.size != claims.size()) {
            known = new Paid(claims);
            paid.put(player, known);
        }
        return known;
    }

    /**
     * Changer d'équipe ne doit pas permettre de réclamer une répétable plus souvent que son délai. L'instant retenu est
     * celui où la quête a été finie : réclamer tard ne retarde pas la fois suivante.
     */
    private boolean claimCooling(UUID player, Quest q) {
        Long last = data().claimedAt.getOrDefault(player, Map.of()).get(q.id());
        return q.repeatable() && last != null && now() < last + q.effectiveCooldownSeconds() * 1000;
    }

    /** Complétions de l'équipe acquises avant l'arrivée du joueur. */
    private int baseline(UUID player, String quest, UUID team) {
        Map<String, Integer> before = data().baseline.get(player);
        return before == null || before.isEmpty() ? 0 : before.getOrDefault(claimKey(quest, team), 0);
    }

    public boolean claimable(UUID player, String questId) {
        Quest q = defs().quests().get(questId);
        return q != null && claimableIn(player, q, teamOf(player));
    }

    private boolean claimableIn(UUID player, Quest q, UUID team) {
        int completions = completions(team, q.id());
        return !q.draft() && completions > 0 && !alreadyClaimed(player, q, team, completions) && !claimCooling(player, q);
    }

    private void markClaimed(UUID player, Quest q, UUID team) {
        QuestProgress p = teamProgress(team, q.id());
        Map<String, Integer> claims = data().claimed.computeIfAbsent(player, k -> new LinkedHashMap<>());
        Paid known = paid(player, claims);
        int n = p == null ? 0 : p.completions;
        claims.put(claimKey(q.id(), team), n);
        known.size = claims.size();
        if (n > 0) {
            known.quests.add(q.id());
        }
        if (q.repeatable()) {
            data().claimedAt.computeIfAbsent(player, k -> new LinkedHashMap<>())
                    .put(q.id(), p == null ? now() : p.lastCompletedAt);
        }
        data().setDirty();
    }

    /**
     * Une récompense par réclamation : les complétions antérieures non réclamées d'une quête répétable sont soldées avec
     * elle (rejoindre une équipe qui l'a faite cent fois ne rapporte pas cent fois). Rien n'est marqué tant qu'une
     * récompense ne peut pas être donnée.
     */
    public ClaimResult claim(ServerPlayer p, String questId) {
        return claim(p, questId, List.of());
    }

    /** {@code picks} : le lot retenu pour chaque récompense au choix, dans l'ordre. */
    public ClaimResult claim(ServerPlayer p, String questId, List<Integer> picks) {
        Quest q = defs().quests().get(questId);
        if (q == null || q.draft()) {
            return ClaimResult.UNKNOWN_QUEST;
        }
        if (!ChroniclesConfig.enabled() || !Guard.realPlayer(p)) {
            return ClaimResult.NOT_COMPLETE;
        }
        UUID team = teamOf(p.getUUID());
        int completions = completions(team, questId);
        if (completions <= 0) {
            return ClaimResult.NOT_COMPLETE;
        }
        if (alreadyClaimed(p.getUUID(), q, team, completions) || claimCooling(p.getUUID(), q)) {
            return ClaimResult.ALREADY_CLAIMED;
        }
        if (!q.rewards().stream().allMatch(r -> r.available(server))) {
            SkyzerBeyond.LOGGER.warn("[Chronicles] reward of {} not found (table or item): claim by {} refused",
                    questId, p.getGameProfile().getName());
            p.sendSystemMessage(Texts.tr("chronicles.reward_unavailable"));
            return ClaimResult.REWARD_UNAVAILABLE;
        }
        List<Reward> given = new ArrayList<>();
        int next = 0;
        for (Reward r : q.rewards()) {
            if (r instanceof ChoiceReward choice) {
                List<Reward> lot = next < picks.size() ? choice.lot(picks.get(next)) : List.of();
                if (lot.isEmpty()) {
                    return ClaimResult.CHOICE_NEEDED;
                }
                given.addAll(lot);
                next++;
            } else {
                given.add(r);
            }
        }
        markClaimed(p.getUUID(), q, team);
        String ref = "chronicles:" + questId + "#" + completions;
        RewardGranter.grant(p, crewShare(p, q, team, completions, given, ref), ref);
        notifyChanged(team, Set.of(questId));
        return ClaimResult.OK;
    }

    /**
     * La part de l'Équipage va une seule fois dans sa Caisse, au premier qui réclame ; un joueur sans Équipage la reçoit
     * comme le reste.
     */
    private List<Reward> crewShare(ServerPlayer p, Quest q, UUID team, int completions, List<Reward> rewards, String ref) {
        CrewService crews = CrewService.get(server);
        if (rewards.stream().noneMatch(ChroniclesService::forCrew) || crews.byId(team).isEmpty()) {
            return rewards;
        }
        QuestProgress progress = progressOrCreate(team, q);
        if (progress.crewPaid < completions) {
            progress.crewPaid = completions;
            data().setDirty();
            long cents = rewards.stream().filter(ChroniclesService::forCrew).mapToLong(r -> ((EclatsReward) r).cents()).sum();
            crews.reward(team, p.getGameProfile().getName(), cents, ref);
        }
        return rewards.stream().filter(r -> !forCrew(r)).toList();
    }

    private static boolean forCrew(Reward r) {
        return r instanceof EclatsReward e && e.crew();
    }

    /** Tout ce qui se réclame sans rien demander ; les quêtes à récompense au choix restent à réclamer une par une. */
    public int claimAll(ServerPlayer p) {
        int n = 0;
        for (String id : List.copyOf(view(teamOf(p.getUUID())).finished)) {
            if (claimable(p.getUUID(), id) && claim(p, id) == ClaimResult.OK) {
                n++;
            }
        }
        return n;
    }

    public int unclaimedCount(UUID player) {
        UUID team = teamOf(player);
        Map<String, Quest> quests = defs().quests();
        Set<String> paid = paidOnce(player);
        return (int) view(team).finished.stream().filter(id -> !paid.contains(id) || quests.get(id).repeatable())
                .filter(id -> claimableIn(player, quests.get(id), team)).count();
    }

    public int unclaimedIn(UUID player, String chapterId) {
        UUID team = teamOf(player);
        Set<String> paid = paidOnce(player), finished = view(team).finished;
        return (int) defs().questsOfChapter(chapterId).stream()
                .filter(q -> finished.contains(q.id()) && (!paid.contains(q.id()) || q.repeatable()))
                .filter(q -> claimableIn(player, q, team)).count();
    }

    /** Quêtes dont ce joueur a déjà pris la récompense au moins une fois : pour une quête unique, c'est réglé. */
    private Set<String> paidOnce(UUID player) {
        Map<String, Integer> claims = data().claimed.get(player);
        return claims == null ? Set.of() : paid(player, claims).quests;
    }

    // ---------------------------------------------------------------- lecture du livre

    @Nullable
    public String lastChapter(UUID player) {
        return data().lastChapter.get(player);
    }

    public void readChapter(UUID player, String chapter) {
        if (!chapter.equals(data().lastChapter.put(player, chapter))) {
            data().setDirty();
        }
    }

    @Nullable
    public String followed(UUID player) {
        return data().followed.get(player);
    }

    /** {@code null} : ne plus rien suivre. */
    public void follow(UUID player, @Nullable String questId) {
        String before = questId == null ? data().followed.remove(player) : data().followed.put(player, questId);
        if (!java.util.Objects.equals(before, questId)) {
            data().setDirty();
        }
    }

    // ---------------------------------------------------------------- temps et équipes

    /** Avant de quitter une équipe : ce qui y est fini mais pas réclamé est mis de côté pour le courrier. */
    private void keepUnclaimed(UUID player, UUID team) {
        for (String id : List.copyOf(view(team).finished)) {
            Quest q = defs().quests().get(id);
            if (claimableIn(player, q, team)) {
                markClaimed(player, q, team);
                if (!q.rewards().isEmpty()) {
                    data().owed.computeIfAbsent(player, k -> new ArrayList<>()).add(q.id());
                }
            }
        }
        ServerPlayer online = server.getPlayerList().getPlayer(player);
        if (online != null) {
            mailOwed(online);
        }
    }

    /** Envoie au courrier ce qui avait été mis de côté ; une récompense indisponible attend la prochaine connexion. */
    public void mailOwed(ServerPlayer p) {
        List<String> owed = data().owed.remove(p.getUUID());
        if (owed == null || !Guard.realPlayer(p)) {
            return;
        }
        List<String> later = new ArrayList<>();
        for (String id : owed) {
            Quest q = defs().quests().get(id);
            if (q == null || !q.rewards().stream().allMatch(r -> r.available(server))) {
                later.add(id);
                continue;
            }
            RewardGranter.mail(p, q.rewards().stream().filter(r -> !forCrew(r)).toList(),
                    Texts.tr("chronicles.mail.left", q.title().toComponent(lang(p))), "chronicles:" + id + "/left");
        }
        if (!later.isEmpty()) {
            data().owed.put(p.getUUID(), later);
        }
        data().setDirty();
        if (later.size() < owed.size()) {
            p.sendSystemMessage(Texts.tr("chronicles.mail.sent", owed.size() - later.size()));
        }
    }

    /** Langue des textes saisis par le staff pour ce joueur. */
    public static String lang(ServerPlayer p) {
        return "fr".equals(Money.locale(p).getLanguage()) ? "fr_fr" : "en_us";
    }

    private static QuestProgress copy(QuestProgress p) {
        return QuestProgress.load(p.save().copy());
    }

    /** Fonder un Équipage : il reprend la progression, les réclamations et l'Acte de son fondateur (E3.6). */
    public void foundTeam(UUID founder, UUID team) {
        ChroniclesData d = data();
        Map<String, QuestProgress> quests = new LinkedHashMap<>();
        d.teams.getOrDefault(founder, Map.of()).forEach((id, p) -> quests.put(id, copy(p)));
        d.teams.put(team, quests);
        views.remove(team);
        Map<String, Integer> claims = d.claimed.get(founder);
        if (claims != null) {
            for (String id : quests.keySet()) {
                Integer n = claims.get(claimKey(id, founder));
                if (n != null) {
                    claims.put(claimKey(id, team), n);
                }
            }
        }
        if (d.actOverride.containsKey(founder)) {
            d.actOverride.put(team, d.actOverride.get(founder));
        }
        d.setDirty();
    }

    /** Rejoindre : ce que l'équipe a fini avant l'arrivée ne se réclame pas. */
    public void joinTeam(UUID player, UUID team) {
        ChroniclesData d = data();
        Map<String, Integer> base = d.baseline.computeIfAbsent(player, k -> new LinkedHashMap<>());
        d.teams.getOrDefault(team, Map.of()).forEach((id, p) -> {
            if (p.completions > 0) {
                base.put(claimKey(id, team), p.completions);
            }
        });
        d.setDirty();
    }

    /**
     * Partir : la progression personnelle revient, plus les quêtes réclamées dans l'équipe. Elles y sont soldées : rien
     * de ce qui a déjà payé ne redevient réclamable.
     */
    public void leaveTeam(UUID player, UUID team) {
        keepUnclaimed(player, team);
        ChroniclesData d = data();
        Map<String, Integer> claims = d.claimed.getOrDefault(player, Map.of());
        for (Map.Entry<String, QuestProgress> e : Map.copyOf(d.teams.getOrDefault(team, Map.of())).entrySet()) {
            String id = e.getKey();
            Integer claimed = claims.get(claimKey(id, team));
            if (claimed == null || claimed <= 0 || claimed.equals(claims.get(claimKey(id, player)))) {
                continue;
            }
            Map<String, QuestProgress> own = d.teams.computeIfAbsent(player, k -> new LinkedHashMap<>());
            QuestProgress mine = own.get(id);
            QuestProgress merged = mine != null && mine.completions >= e.getValue().completions ? mine : copy(e.getValue());
            own.put(id, merged);
            claims.put(claimKey(id, player), merged.completions);
        }
        views.remove(player);
        paid.remove(player);
        Map<String, Integer> base = d.baseline.get(player);
        if (base != null) {
            base.keySet().removeIf(k -> k.endsWith("@" + team));
            if (base.isEmpty()) {
                d.baseline.remove(player);
            }
        }
        d.setDirty();
    }

    /** L'équipe n'existe plus : sa progression s'efface (chaque membre est parti avant par {@link #leaveTeam}). */
    public void dropTeam(UUID team) {
        ChroniclesData d = data();
        d.teams.remove(team);
        views.remove(team);
        d.actOverride.remove(team);
        d.setDirty();
    }

    public void onTeamChanged(UUID player) {
        notifyChanged(teamOf(player), Set.copyOf(defs().quests().keySet()));
        LISTENERS.forEach(l -> l.teamChanged(server, player));
    }

    /**
     * Remet à zéro les quêtes répétables dont le délai est passé, pour les équipes en jeu (pour les autres, l'état se lit déjà
     * comme si c'était fait).
     */
    public void tick() {
        if (!ChroniclesConfig.enabled()) {
            return;
        }
        Set<UUID> teams = new LinkedHashSet<>();
        server.getPlayerList().getPlayers().forEach(p -> teams.add(teamOf(p.getUUID())));
        for (UUID team : teams) {
            Set<String> changed = new LinkedHashSet<>();
            for (String id : List.copyOf(view(team).resting)) {
                if (restartIfDue(team, defs().quests().get(id))) {
                    changed.add(id);
                }
            }
            if (!changed.isEmpty()) {
                notifyChanged(team, changed);
            }
        }
    }
}
