package fr.eriniumgroup.skyzer.domain;

import java.util.UUID;

/** Un joueur, ou un Équipage. */
public record DomainOwner(boolean crew, UUID id) {

    public static DomainOwner player(UUID id) {
        return new DomainOwner(false, id);
    }

    public static DomainOwner crew(UUID id) {
        return new DomainOwner(true, id);
    }
}
