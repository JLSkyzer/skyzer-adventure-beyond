package fr.eriniumgroup.skyzer.chronicles.tracking;

import fr.eriniumgroup.skyzer.chronicles.ChronicleRepository;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesConfig;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.chronicles.model.ChronicleDefinitions;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.objective.AdvancementObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.EnergyObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.EventObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.FluidObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.ItemObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.Objective;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveKeys;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveType;
import fr.eriniumgroup.skyzer.chronicles.objective.PlaceObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.StatObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.XpLevelObjective;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestProgress;
import fr.eriniumgroup.skyzer.core.network.Guard;
import net.minecraft.advancements.Advancement;
import net.minecraft.resources.ResourceLocation;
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

    /** Relus à chaque passage, avec les objets portés. */
    private static final List<ObjectiveType> READ = List.of(ObjectiveType.XP_LEVEL, ObjectiveType.ADVANCEMENT,
            ObjectiveType.PLACE, ObjectiveType.EVENT, ObjectiveType.FLUID, ObjectiveType.ENERGY, ObjectiveType.STAT);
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
        ChronicleDefinitions defs = ChronicleRepository.get().definitions();
        List<Carried> carried = members.stream().map(Carried::new).toList();
        releaseHeld(server, service, defs, team, carried);
        // d'un objet porté vers les quêtes qui le demandent, et non de chaque quête vers l'inventaire
        Set<ResourceLocation> items = new LinkedHashSet<>();
        carried.forEach(c -> items.addAll(c.items()));
        for (ResourceLocation id : items) {
            defs.targeting(ObjectiveType.ITEM, id).forEach(q -> read(server, service, team, carried, q, ObjectiveType.ITEM));
        }
        if (!items.isEmpty()) {
            defs.targeting(ObjectiveType.ITEM, ObjectiveKeys.ANY_TARGET).forEach(q -> read(server, service, team, carried, q, ObjectiveType.ITEM));
        }
        for (ObjectiveType type : READ) {
            // copie : une quête finie en route change la liste
            for (String id : service.open(team, type).toArray(new String[0])) {
                read(server, service, team, carried, defs.quests().get(id), type);
            }
        }
    }

    /** Relit les objectifs de ce type d'une quête ; du moins au plus long, pour s'arrêter dès qu'il n'y a rien à écrire. */
    private static void read(MinecraftServer server, ChroniclesService service, UUID team, List<Carried> carried, Quest q, ObjectiveType type) {
        for (int i = 0; i < q.objectives().size(); i++) {
            Objective o = q.objectives().get(i);
            if (o.type() != type || o instanceof ItemObjective item && item.consume()) {
                continue;
            }
            long seen = seen(server, carried, q, o);
            if (seen <= 0) {
                continue;
            }
            QuestProgress p = service.progressOfTeam(team, q.id());
            // une quête répétable prête à recommencer repart de zéro : l'ancien compteur ne vaut plus
            long current = p == null || p.complete ? 0 : p.counter(i);
            // le meilleur nombre atteint est gardé : dépenser ensuite ce qu'on a réuni ne fait pas reculer
            if (current < o.required() && seen > current && service.statusOfTeam(team, q).active()) {
                service.setProgress(team, q.id(), i, seen);
            }
        }
    }

    /** Ce que l'équipe montre maintenant pour cet objectif. */
    private static long seen(MinecraftServer server, List<Carried> members, Quest q, Objective o) {
        if (o instanceof ItemObjective item) {
            return best(members, m -> m.count(item));
        }
        if (o instanceof AdvancementObjective a) {
            Advancement advancement = server.getAdvancements().getAdvancement(a.advancement());
            return advancement != null && done(advancement, members) ? 1 : 0;
        }
        // ce qui a été fait avant la quête compte, sauf pour une quête à refaire
        if (o instanceof PlaceObjective b) {
            return q.repeatable() ? 0 : members.stream().mapToLong(m -> m.placed(b)).sum();
        }
        if (o instanceof EventObjective e) {
            return q.repeatable() ? 0 : best(members, m -> QuestEvents.already(m.player, e.event()));
        }
        return best(members, m -> state(m, o));
    }

    private static long state(Carried m, Objective o) {
        if (o instanceof XpLevelObjective) {
            return m.player.experienceLevel;
        }
        if (o instanceof FluidObjective f) {
            return m.fluid(f);
        }
        if (o instanceof EnergyObjective) {
            return m.energy();
        }
        return o instanceof StatObjective s ? m.stat(s) : 0;
    }

    private static long best(List<Carried> members, ToLongFunction<Carried> value) {
        long best = 0;
        for (Carried m : members) {
            best = Math.max(best, value.applyAsLong(m));
        }
        return best;
    }

    private static boolean done(Advancement advancement, List<Carried> members) {
        return members.stream().anyMatch(m -> m.player.getAdvancements().getOrStartProgress(advancement).isDone());
    }

    /**
     * Les objectifs d'état d'une répétable qui ont déjà servi se libèrent dès qu'on les voit faux, quel que soit l'état
     * de la quête (pendant le délai aussi).
     */
    private static void releaseHeld(MinecraftServer server, ChroniclesService service, ChronicleDefinitions defs, UUID team,
                                    List<Carried> members) {
        for (String id : List.copyOf(service.holding(team))) {
            Quest q = defs.quests().get(id);
            for (int i = 0; i < q.objectives().size(); i++) {
                if (service.held(team, q.id(), i) && !satisfied(server, members, q.objectives().get(i))) {
                    service.release(team, q.id(), i);
                }
            }
        }
    }

    private static boolean satisfied(MinecraftServer server, List<Carried> members, Objective o) {
        if (o instanceof ItemObjective item) {
            return members.stream().anyMatch(m -> m.count(item) >= item.required());
        }
        if (o instanceof XpLevelObjective xp) {
            return members.stream().anyMatch(m -> m.player.experienceLevel >= xp.level());
        }
        if (o instanceof AdvancementObjective a) {
            Advancement advancement = server.getAdvancements().getAdvancement(a.advancement());
            return advancement == null || done(advancement, members);
        }
        if (o instanceof FluidObjective || o instanceof EnergyObjective || o instanceof StatObjective) {
            return best(members, m -> state(m, o)) >= o.required();
        }
        return members.stream().anyMatch(m -> VisitTicker.matches(m.player, o));
    }
}
