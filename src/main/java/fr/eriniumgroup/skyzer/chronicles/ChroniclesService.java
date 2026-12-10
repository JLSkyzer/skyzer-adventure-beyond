package fr.eriniumgroup.skyzer.chronicles;

import fr.eriniumgroup.skyzer.chronicles.model.ChronicleDefinitions;
import fr.eriniumgroup.skyzer.chronicles.model.Dependencies;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.objective.Objective;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveType;
import fr.eriniumgroup.skyzer.chronicles.progress.ChroniclesData;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestProgress;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestRules;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestStatus;
import fr.eriniumgroup.skyzer.chronicles.team.TeamResolvers;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.economy.reward.RewardGranter;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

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
    }

    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();
    private static ChroniclesService instance;
    private static volatile Clock clock = Clock.systemUTC();

    private final MinecraftServer server;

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

    @Nullable
    private QuestProgress teamProgress(UUID team, String questId) {
        Map<String, QuestProgress> quests = data().teams.get(team);
        return quests == null ? null : quests.get(questId);
    }

    private QuestProgress progressOrCreate(UUID team, Quest q) {
        QuestProgress p = data().teams.computeIfAbsent(team, k -> new LinkedHashMap<>())
                .computeIfAbsent(q.id(), k -> new QuestProgress());
        p.ensureSize(q.objectives().size());
        return p;
    }

    @Nullable
    public QuestProgress progress(UUID player, String questId) {
        return teamProgress(teamOf(player), questId);
    }

    public int completions(UUID team, String questId) {
        QuestProgress p = teamProgress(team, questId);
        return p == null ? 0 : p.completions;
    }

    /** Dépendances limitées aux quêtes qui existent : une référence cassée ne bloque personne. */
    private static Quest withKnownDependencies(Quest q) {
        List<String> known = q.dependencies().quests().stream().filter(defs().quests()::containsKey).toList();
        return known.size() == q.dependencies().quests().size() ? q
                : q.withDependencies(new Dependencies(q.dependencies().mode(), known));
    }

    public QuestStatus statusOfTeam(UUID team, Quest q) {
        return QuestRules.status(withKnownDependencies(q), teamProgress(team, q.id()), d -> completions(team, d) > 0, now());
    }

    public QuestStatus status(UUID player, String questId) {
        Quest q = defs().quests().get(questId);
        return q == null ? QuestStatus.HIDDEN : statusOfTeam(teamOf(player), q);
    }

    /** Vrai si une quête active de l'équipe attend un objectif de ce type. */
    public boolean hasActive(UUID team, ObjectiveType type) {
        return ChronicleRepository.get().questsWith(type).stream().anyMatch(q -> statusOfTeam(team, q).active());
    }

    public int currentAct(UUID player) {
        UUID team = teamOf(player);
        Integer forced = data().actOverride.get(team);
        if (forced != null) {
            return forced;
        }
        return QuestRules.actOf(defs().quests().values().stream().filter(q -> completions(team, q.id()) > 0).toList());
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
            return true;
        }
        return false;
    }

    /** Un événement du joueur (kill, craft…) fait avancer les quêtes actives de son équipe. */
    public void addProgress(ServerPlayer actor, ObjectiveType type, Predicate<Objective> matches, long delta) {
        if (!ChroniclesConfig.enabled() || delta == 0 || !Guard.realPlayer(actor)) {
            return;
        }
        UUID team = teamOf(actor.getUUID());
        // la liste des quêtes éligibles est figée avant toute écriture : un même événement n'avance pas la suite débloquée
        List<Quest> eligible = ChronicleRepository.get().questsWith(type).stream()
                .filter(q -> statusOfTeam(team, q).active()).toList();
        Set<String> changed = new LinkedHashSet<>();
        List<Quest> done = new ArrayList<>();
        for (Quest q : eligible) {
            boolean touched = false;
            for (int i = 0; i < q.objectives().size(); i++) {
                Objective o = q.objectives().get(i);
                if (o.type() != type || !matches.test(o)) {
                    continue;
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

    /** Valeur absolue (possession, niveau, progrès), bornée à la cible ; sans effet si la quête n'est pas active. */
    public void setProgress(UUID teamKey, String questId, int objective, long value) {
        Quest q = defs().quests().get(questId);
        if (!ChroniclesConfig.enabled() || q == null || objective < 0 || objective >= q.objectives().size()
                || !statusOfTeam(teamKey, q).active()) {
            return;
        }
        restartIfDue(teamKey, q);
        long bounded = Math.max(0, Math.min(q.objectives().get(objective).required(), value));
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
        if (!ChroniclesConfig.enabled() || q == null) {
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

    /** Remet à zéro la progression de l'équipe et les réclamations de ses membres ; {@code null} = tout. */
    public void reset(UUID player, @Nullable String questId) {
        UUID team = teamOf(player);
        ChroniclesData d = data();
        Map<String, QuestProgress> quests = d.teams.getOrDefault(team, Map.of());
        Set<String> ids = new LinkedHashSet<>(questId == null ? quests.keySet() : Set.of(questId));
        if (d.teams.containsKey(team)) {
            d.teams.get(team).keySet().removeAll(ids);
        }
        Set<UUID> members = new LinkedHashSet<>(TeamResolvers.active().members(team));
        members.add(player);
        for (UUID member : members) {
            Map<String, Integer> claims = d.claimed.get(member);
            if (claims != null) {
                if (questId == null) {
                    claims.clear();
                } else {
                    claims.remove(questId);
                }
            }
        }
        d.setDirty();
        notifyChanged(team, ids);
    }

    private void completeIfDone(UUID team, Quest q, List<Quest> done) {
        QuestProgress p = progressOrCreate(team, q);
        if (!p.complete && QuestRules.objectivesDone(q, p)) {
            p.complete = true;
            p.completions++;
            p.lastCompletedAt = now();
            done.add(q);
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

    public boolean claimable(UUID player, String questId) {
        int completions = completions(teamOf(player), questId);
        return completions > data().claimed.getOrDefault(player, Map.of()).getOrDefault(questId, 0);
    }

    /**
     * Une récompense par réclamation : les complétions antérieures non réclamées d'une quête répétable sont soldées avec
     * elle (rejoindre une équipe qui l'a faite cent fois ne rapporte pas cent fois).
     */
    public ClaimResult claim(ServerPlayer p, String questId) {
        Quest q = defs().quests().get(questId);
        if (q == null) {
            return ClaimResult.UNKNOWN_QUEST;
        }
        if (!ChroniclesConfig.enabled() || !Guard.realPlayer(p)) {
            return ClaimResult.NOT_COMPLETE;
        }
        int completions = completions(teamOf(p.getUUID()), questId);
        if (completions <= 0) {
            return ClaimResult.NOT_COMPLETE;
        }
        Map<String, Integer> claims = data().claimed.computeIfAbsent(p.getUUID(), k -> new LinkedHashMap<>());
        if (claims.getOrDefault(questId, 0) >= completions) {
            return ClaimResult.ALREADY_CLAIMED;
        }
        claims.put(questId, completions);
        data().setDirty();
        RewardGranter.grant(p, q.rewards(), "chronicles:" + questId + "#" + completions);
        notifyChanged(teamOf(p.getUUID()), Set.of(questId));
        return ClaimResult.OK;
    }

    public int claimAll(ServerPlayer p) {
        int n = 0;
        for (String id : List.copyOf(defs().quests().keySet())) {
            if (claimable(p.getUUID(), id) && claim(p, id) == ClaimResult.OK) {
                n++;
            }
        }
        return n;
    }

    public int unclaimedCount(UUID player) {
        return (int) defs().quests().keySet().stream().filter(id -> claimable(player, id)).count();
    }

    // ---------------------------------------------------------------- temps et équipes

    public void onTeamChanged(UUID player) {
        notifyChanged(teamOf(player), Set.copyOf(defs().quests().keySet()));
    }

    /** Remet à zéro les quêtes répétables dont le délai est passé. */
    public void tick() {
        if (!ChroniclesConfig.enabled()) {
            return;
        }
        List<Quest> repeatable = defs().quests().values().stream().filter(Quest::repeatable).toList();
        if (repeatable.isEmpty()) {
            return;
        }
        for (UUID team : List.copyOf(data().teams.keySet())) {
            Set<String> changed = new LinkedHashSet<>();
            for (Quest q : repeatable) {
                if (restartIfDue(team, q)) {
                    changed.add(q.id());
                }
            }
            if (!changed.isEmpty()) {
                notifyChanged(team, changed);
            }
        }
    }
}
