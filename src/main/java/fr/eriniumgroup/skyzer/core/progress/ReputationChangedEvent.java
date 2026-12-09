package fr.eriniumgroup.skyzer.core.progress;

import net.minecraftforge.eventbus.api.Event;

import java.util.UUID;

/** Posté sur le bus Forge quand la réputation d'un joueur change (non annulable). */
public class ReputationChangedEvent extends Event {

    private final UUID player;
    private final SkyzerOrder order;
    private final long oldValue;
    private final long newValue;
    private final String reason;

    public ReputationChangedEvent(UUID player, SkyzerOrder order, long oldValue, long newValue, String reason) {
        this.player = player;
        this.order = order;
        this.oldValue = oldValue;
        this.newValue = newValue;
        this.reason = reason;
    }

    public UUID player() { return player; }
    public SkyzerOrder order() { return order; }
    public long oldValue() { return oldValue; }
    public long newValue() { return newValue; }
    public String reason() { return reason; }
}
