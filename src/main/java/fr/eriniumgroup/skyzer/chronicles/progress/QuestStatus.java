package fr.eriniumgroup.skyzer.chronicles.progress;

/** État d'une quête pour une équipe. */
public enum QuestStatus {
    HIDDEN, LOCKED, AVAILABLE, IN_PROGRESS, COMPLETE, COOLDOWN;

    /** Les objectifs peuvent avancer. */
    public boolean active() {
        return this == AVAILABLE || this == IN_PROGRESS;
    }
}
