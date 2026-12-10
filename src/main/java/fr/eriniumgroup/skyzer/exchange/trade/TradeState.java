package fr.eriniumgroup.skyzer.exchange.trade;

/**
 * Validations d'un échange (logique pure). Chaque côté valide deux fois : « Prêt », puis « Confirmer », la confirmation
 * n'étant possible qu'une fois l'autre prêt. Toute modification d'offre remet tout à zéro et verrouille un instant.
 */
public final class TradeState {

    public enum Side { A, B }

    public enum Status { EDITING, READY, CONFIRMED }

    private final int relockTicks;
    private final Status[] status = {Status.EDITING, Status.EDITING};
    private long lockedUntil;
    private boolean everChanged;

    public TradeState(int relockTicks) {
        this.relockTicks = relockTicks;
    }

    public void onOfferChanged(long nowTick) {
        status[0] = Status.EDITING;
        status[1] = Status.EDITING;
        lockedUntil = nowTick + relockTicks;
        everChanged = true;
    }

    public boolean validate(Side s, long nowTick) {
        if (lockRemaining(nowTick) > 0) {
            return false;
        }
        int me = s.ordinal(), other = 1 - me;
        if (status[me] == Status.EDITING) {
            status[me] = Status.READY;
            return true;
        }
        if (status[me] == Status.READY && status[other] != Status.EDITING) {
            status[me] = Status.CONFIRMED;
            return true;
        }
        return false;
    }

    public boolean bothConfirmed() {
        return status[0] == Status.CONFIRMED && status[1] == Status.CONFIRMED;
    }

    public Status status(Side s) {
        return status[s.ordinal()];
    }

    public long lockRemaining(long nowTick) {
        return everChanged ? Math.max(0, lockedUntil - nowTick) : 0;
    }
}
