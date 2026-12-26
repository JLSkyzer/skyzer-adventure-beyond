package fr.eriniumgroup.skyzer.crew;

import net.minecraftforge.eventbus.api.Event;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Un Équipage a changé. Posté sur le fil serveur après la mise à jour des données, dans le même appel : un auditeur
 * voit déjà les nouveaux droits. À la dissolution, {@link #crew()} garde ses membres d'avant.
 */
public final class CrewEvent extends Event {

    public enum Kind { FOUNDED, JOINED, LEFT, DISSOLVED, CHANGED }

    private final Crew crew;
    private final Kind kind;
    @Nullable
    private final UUID player;

    public CrewEvent(Crew crew, Kind kind, @Nullable UUID player) {
        this.crew = crew;
        this.kind = kind;
        this.player = player;
    }

    public Crew crew() {
        return crew;
    }

    public Kind kind() {
        return kind;
    }

    /** Joueur arrivé ou parti. */
    @Nullable
    public UUID player() {
        return player;
    }
}
