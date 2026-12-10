package fr.eriniumgroup.skyzer.chronicles.tracking;

import fr.eriniumgroup.skyzer.chronicles.ChronicleRepository;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesConfig;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.objective.AdvancementObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.ItemObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.Objective;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveType;
import fr.eriniumgroup.skyzer.chronicles.objective.XpLevelObjective;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestProgress;
import fr.eriniumgroup.skyzer.core.network.Guard;
import net.minecraft.advancements.Advancement;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Objectifs d'état (posséder, niveau, progrès) : relus à intervalle, pour toute l'équipe à la fois (la valeur la plus
 * haute des membres en ligne, sinon deux joueurs se contrediraient sans fin).
 */
public final class PossessionTicker {

    private PossessionTicker() {}

    public static void tick(MinecraftServer server) {
        ChroniclesService service = ChroniclesService.get(server);
        Map<UUID, List<ServerPlayer>> teams = new LinkedHashMap<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (Guard.realPlayer(p)) {
                teams.computeIfAbsent(service.teamOf(p.getUUID()), k -> new ArrayList<>()).add(p);
            }
        }
        teams.forEach((team, members) -> evaluate(server, team, members));
    }

    /** Aussi appelé à l'ouverture du livre. */
    public static void evaluate(MinecraftServer server, UUID team, List<ServerPlayer> members) {
        if (!ChroniclesConfig.enabled() || members.isEmpty()) {
            return;
        }
        ChroniclesService service = ChroniclesService.get(server);
        ChronicleRepository repo = ChronicleRepository.get();
        releaseHeld(server, service, repo, team, members);
        Set<Quest> quests = new LinkedHashSet<>(repo.questsWith(ObjectiveType.ITEM));
        quests.addAll(repo.questsWith(ObjectiveType.XP_LEVEL));
        quests.addAll(repo.questsWith(ObjectiveType.ADVANCEMENT));
        for (Quest q : quests) {
            for (int i = 0; i < q.objectives().size(); i++) {
                if (!service.statusOfTeam(team, q).active()) {
                    break;
                }
                Objective o = q.objectives().get(i);
                QuestProgress p = service.progress(members.get(0).getUUID(), q.id());
                // une quête répétable prête à recommencer repart de zéro : l'ancien compteur ne vaut plus
                long current = p == null || p.complete ? 0 : p.counter(i);
                if (o instanceof ItemObjective item && !item.consume()) {
                    long best = members.stream().mapToLong(m -> ItemMatch.count(m.getInventory(), item)).max().orElse(0);
                    service.setProgress(team, q.id(), i, best);
                } else if (o instanceof XpLevelObjective) {
                    long best = members.stream().mapToLong(m -> m.experienceLevel).max().orElse(0);
                    service.setProgress(team, q.id(), i, Math.max(current, best));
                } else if (o instanceof AdvancementObjective a) {
                    Advancement advancement = server.getAdvancements().getAdvancement(a.advancement());
                    if (advancement != null && done(advancement, members)) {
                        service.setProgress(team, q.id(), i, 1);
                    }
                }
            }
        }
    }

    private static boolean done(Advancement advancement, List<ServerPlayer> members) {
        return members.stream().anyMatch(m -> m.getAdvancements().getOrStartProgress(advancement).isDone());
    }

    /**
     * Les objectifs d'état d'une répétable qui ont déjà servi se libèrent dès qu'on les voit faux, quel que soit l'état
     * de la quête (pendant le délai aussi).
     */
    private static void releaseHeld(MinecraftServer server, ChroniclesService service, ChronicleRepository repo, UUID team,
                                    List<ServerPlayer> members) {
        Set<Quest> quests = new LinkedHashSet<>();
        for (ObjectiveType type : List.of(ObjectiveType.ITEM, ObjectiveType.XP_LEVEL, ObjectiveType.ADVANCEMENT,
                ObjectiveType.VISIT_BIOME, ObjectiveType.VISIT_DIMENSION, ObjectiveType.VISIT_STRUCTURE)) {
            repo.questsWith(type).stream().filter(Quest::repeatable).forEach(quests::add);
        }
        for (Quest q : quests) {
            for (int i = 0; i < q.objectives().size(); i++) {
                if (service.held(team, q.id(), i) && !satisfied(server, members, q.objectives().get(i))) {
                    service.release(team, q.id(), i);
                }
            }
        }
    }

    private static boolean satisfied(MinecraftServer server, List<ServerPlayer> members, Objective o) {
        if (o instanceof ItemObjective item) {
            return members.stream().anyMatch(m -> ItemMatch.count(m.getInventory(), item) >= item.required());
        }
        if (o instanceof XpLevelObjective xp) {
            return members.stream().anyMatch(m -> m.experienceLevel >= xp.level());
        }
        if (o instanceof AdvancementObjective a) {
            Advancement advancement = server.getAdvancements().getAdvancement(a.advancement());
            return advancement == null || done(advancement, members);
        }
        return members.stream().anyMatch(m -> VisitTicker.matches(m, o));
    }
}
