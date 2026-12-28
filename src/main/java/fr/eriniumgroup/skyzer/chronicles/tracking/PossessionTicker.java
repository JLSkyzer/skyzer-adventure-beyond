package fr.eriniumgroup.skyzer.chronicles.tracking;

import fr.eriniumgroup.skyzer.chronicles.ChronicleRepository;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesConfig;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.objective.AdvancementObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.EnergyObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.EventObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.FluidObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.ItemObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.Objective;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveType;
import fr.eriniumgroup.skyzer.chronicles.objective.PlaceObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.StatObjective;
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
import java.util.function.ToLongFunction;

/**
 * Objectifs d'état (posséder, niveau, progrès, statistique…) : relus à intervalle, pour toute l'équipe à la fois (la valeur la plus
 * haute des membres en ligne, sinon deux joueurs se contrediraient sans fin).
 */
public final class PossessionTicker {

    /** Relus à chaque passage. */
    private static final List<ObjectiveType> READ = List.of(ObjectiveType.ITEM, ObjectiveType.XP_LEVEL, ObjectiveType.ADVANCEMENT,
            ObjectiveType.PLACE, ObjectiveType.EVENT, ObjectiveType.FLUID, ObjectiveType.ENERGY, ObjectiveType.STAT);
    /** Objectifs d'état d'une quête à refaire, qui doivent redevenir faux avant de recompter. */
    private static final List<ObjectiveType> STATES = List.of(ObjectiveType.ITEM, ObjectiveType.XP_LEVEL, ObjectiveType.ADVANCEMENT,
            ObjectiveType.VISIT_BIOME, ObjectiveType.VISIT_DIMENSION, ObjectiveType.VISIT_STRUCTURE, ObjectiveType.ZONE,
            ObjectiveType.FLUID, ObjectiveType.ENERGY, ObjectiveType.STAT);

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
        Set<Quest> quests = new LinkedHashSet<>();
        READ.forEach(type -> quests.addAll(repo.questsWith(type)));
        for (Quest q : quests) {
            for (int i = 0; i < q.objectives().size(); i++) {
                if (!service.statusOfTeam(team, q).active()) {
                    break;
                }
                QuestProgress p = service.progress(members.get(0).getUUID(), q.id());
                // une quête répétable prête à recommencer repart de zéro : l'ancien compteur ne vaut plus
                long current = p == null || p.complete ? 0 : p.counter(i);
                long seen = seen(server, members, q, q.objectives().get(i));
                // le meilleur nombre atteint est gardé : dépenser ensuite ce qu'on a réuni ne fait pas reculer
                if (seen > current) {
                    service.setProgress(team, q.id(), i, seen);
                }
            }
        }
    }

    /** Ce que l'équipe montre maintenant pour cet objectif. */
    private static long seen(MinecraftServer server, List<ServerPlayer> members, Quest q, Objective o) {
        if (o instanceof ItemObjective item) {
            return item.consume() ? 0 : best(members, m -> ItemMatch.count(m.getInventory(), item));
        }
        if (o instanceof AdvancementObjective a) {
            Advancement advancement = server.getAdvancements().getAdvancement(a.advancement());
            return advancement != null && done(advancement, members) ? 1 : 0;
        }
        // ce qui a été fait avant la quête compte, sauf pour une quête à refaire
        if (o instanceof PlaceObjective b) {
            return q.repeatable() ? 0 : members.stream().mapToLong(m -> Readings.placed(m, b)).sum();
        }
        if (o instanceof EventObjective e) {
            return q.repeatable() ? 0 : best(members, m -> QuestEvents.already(m, e.event()));
        }
        return best(members, m -> state(m, o));
    }

    private static long state(ServerPlayer m, Objective o) {
        if (o instanceof XpLevelObjective) {
            return m.experienceLevel;
        }
        if (o instanceof FluidObjective f) {
            return Readings.fluid(m, f);
        }
        if (o instanceof EnergyObjective) {
            return Readings.energy(m);
        }
        return o instanceof StatObjective s ? Readings.stat(m, s) : 0;
    }

    private static long best(List<ServerPlayer> members, ToLongFunction<ServerPlayer> value) {
        return members.stream().mapToLong(value).max().orElse(0);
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
        for (ObjectiveType type : STATES) {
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
        if (o instanceof FluidObjective || o instanceof EnergyObjective || o instanceof StatObjective) {
            return best(members, m -> state(m, o)) >= o.required();
        }
        return members.stream().anyMatch(m -> VisitTicker.matches(m, o));
    }
}
