package fr.eriniumgroup.skyzer.domain;

import net.minecraftforge.eventbus.api.Event;

/** Un Domaine vient de naître, de changer ou de disparaître (posté sur le fil serveur, une fois le changement fait). */
public final class DomainEvent extends Event {

    public enum Kind { CREATED, CHANGED, REMOVED }

    private final Domain domain;
    private final Kind kind;

    public DomainEvent(Domain domain, Kind kind) {
        this.domain = domain;
        this.kind = kind;
    }

    public Domain domain() {
        return domain;
    }

    public Kind kind() {
        return kind;
    }
}
