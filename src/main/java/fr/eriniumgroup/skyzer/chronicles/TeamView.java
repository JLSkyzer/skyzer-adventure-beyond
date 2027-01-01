package fr.eriniumgroup.skyzer.chronicles;

import fr.eriniumgroup.skyzer.chronicles.model.ChronicleDefinitions;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.objective.Objective;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveType;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestProgress;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestStatus;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Ce qui reste à surveiller pour une équipe, tenu à jour quête par quête au lieu d'être recherché parmi toutes les quêtes.
 * Ce n'est qu'un raccourci : l'état d'une quête se relit toujours dans la progression avant d'écrire.
 */
final class TeamView {

    /** Définitions dont cette vue est tirée. */
    ChronicleDefinitions defs;
    /** Quêtes en cours ou qui peuvent le redevenir avec le temps, par genre d'objectif. */
    final Map<ObjectiveType, Set<String>> open = new EnumMap<>(ObjectiveType.class);
    /** Quêtes finies au moins une fois. */
    final Set<String> finished = new LinkedHashSet<>();
    /** Quêtes à refaire qui attendent la fin de leur délai. */
    final Set<String> resting = new LinkedHashSet<>();
    /** Quêtes à refaire dont un objectif d'état doit redevenir faux. */
    final Set<String> holding = new LinkedHashSet<>();

    TeamView(ChronicleDefinitions defs) {
        this.defs = defs;
    }

    Set<String> open(ObjectiveType type) {
        return open.getOrDefault(type, Set.of());
    }

    /** L'éditeur a changé ou retiré cette quête : rien de son ancienne version ne reste. */
    void forget(String quest) {
        open.values().forEach(s -> s.remove(quest));
        finished.remove(quest);
        resting.remove(quest);
        holding.remove(quest);
    }

    void refresh(Quest q, @Nullable QuestProgress p, QuestStatus status) {
        boolean watched = status.active() || status == QuestStatus.COOLDOWN;
        for (Objective o : q.objectives()) {
            if (watched) {
                open.computeIfAbsent(o.type(), k -> new LinkedHashSet<>()).add(q.id());
            } else if (open.containsKey(o.type())) {
                open.get(o.type()).remove(q.id());
            }
        }
        set(finished, q.id(), p != null && p.completions > 0);
        set(resting, q.id(), q.repeatable() && p != null && p.complete);
        set(holding, q.id(), q.repeatable() && p != null && p.holding());
    }

    private static void set(Set<String> in, String quest, boolean present) {
        if (present) {
            in.add(quest);
        } else {
            in.remove(quest);
        }
    }
}
