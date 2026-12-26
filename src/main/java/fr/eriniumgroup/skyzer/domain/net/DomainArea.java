package fr.eriniumgroup.skyzer.domain.net;

import fr.eriniumgroup.skyzer.domain.Relation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

import java.util.Arrays;
import java.util.UUID;

/** Un Domaine tel que le client le dessine. */
public record DomainArea(UUID id, Component title, int color, Relation relation, long[] chunks) {

    void write(FriendlyByteBuf b) {
        b.writeUUID(id);
        b.writeComponent(title);
        b.writeInt(color);
        b.writeEnum(relation);
        b.writeLongArray(chunks);
    }

    static DomainArea read(FriendlyByteBuf b) {
        return new DomainArea(b.readUUID(), b.readComponent(), b.readInt(), b.readEnum(Relation.class), b.readLongArray(null, 8192));
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof DomainArea a && a.id.equals(id) && a.title.equals(title) && a.color == color && a.relation == relation && Arrays.equals(a.chunks, chunks);
    }

    @Override
    public int hashCode() {
        return id.hashCode() * 31 + Arrays.hashCode(chunks);
    }
}
