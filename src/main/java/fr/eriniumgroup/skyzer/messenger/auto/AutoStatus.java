package fr.eriniumgroup.skyzer.messenger.auto;

import java.util.Locale;

/** État affiché d'un terminal automatique. */
public enum AutoStatus {
    IDLE, WAITING_TRIGGER, IN_FLIGHT, QUEUED, QUEUE_FULL, NO_ENERGY, INSUFFICIENT_FUNDS, NO_COMPTOIR, OUTPUT_BLOCKED,
    BELOW_THRESHOLD, ORDER_REFUSED, COMPUTER_DISABLED,
    TOO_LARGE, UNREADABLE_OUTPUT, SUSPENDED, BELOW_COST, DAILY_LIMIT;

    public String key() {
        return "skyzer_beyond.messenger.auto.status." + name().toLowerCase(Locale.ROOT);
    }
}
