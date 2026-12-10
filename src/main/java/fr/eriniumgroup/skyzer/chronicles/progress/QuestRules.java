package fr.eriniumgroup.skyzer.chronicles.progress;

import fr.eriniumgroup.skyzer.chronicles.model.DependencyMode;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.function.Predicate;

/** Règles de progression pures, sans état. */
public final class QuestRules {

    private QuestRules() {}

    public static boolean dependenciesMet(Quest q, Predicate<String> isComplete) {
        var quests = q.dependencies().quests();
        if (quests.isEmpty()) {
            return true;
        }
        return q.dependencies().mode() == DependencyMode.ANY ? quests.stream().anyMatch(isComplete)
                : quests.stream().allMatch(isComplete);
    }

    /** Une quête déjà terminée le reste, même si le staff lui ajoute ensuite une dépendance. */
    public static QuestStatus status(Quest q, @Nullable QuestProgress p, Predicate<String> isComplete, long nowMs) {
        if (p != null && p.complete) {
            if (!q.repeatable()) {
                return QuestStatus.COMPLETE;
            }
            return shouldRestart(q, p, nowMs) ? QuestStatus.AVAILABLE : QuestStatus.COOLDOWN;
        }
        if (!dependenciesMet(q, isComplete)) {
            return q.hiddenUntilUnlocked() ? QuestStatus.HIDDEN : QuestStatus.LOCKED;
        }
        return p != null && p.started() ? QuestStatus.IN_PROGRESS : QuestStatus.AVAILABLE;
    }

    public static boolean shouldRestart(Quest q, QuestProgress p, long nowMs) {
        return q.repeatable() && p.complete && nowMs >= p.lastCompletedAt + q.effectiveCooldownSeconds() * 1000;
    }

    public static boolean objectivesDone(Quest q, QuestProgress p) {
        for (int i = 0; i < q.objectives().size(); i++) {
            if (p.counter(i) < q.objectives().get(i).required()) {
                return false;
            }
        }
        return true;
    }

    /** Borné à {@code [0, required]}, sans débordement. */
    public static long add(long current, long delta, long required) {
        long sum = current + delta;
        if (delta > 0 && sum < current) {
            return required;
        }
        return Math.max(0, Math.min(required, sum));
    }

    public static int actOf(Collection<Quest> completed) {
        int act = 1;
        for (Quest q : completed) {
            act = Math.max(act, q.setsAct());
        }
        return Math.min(3, act);
    }
}
