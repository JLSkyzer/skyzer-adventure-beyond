package fr.eriniumgroup.skyzer.warehouse.net;

import net.minecraft.network.FriendlyByteBuf;

import java.util.UUID;

/** Un joueur clique sur ce Porteur pour monter dessus. Le serveur vérifie la distance et le droit. */
public record C2SRide(UUID porter) {

    public static void encode(C2SRide m, FriendlyByteBuf buf) {
        buf.writeUUID(m.porter);
    }

    public static C2SRide decode(FriendlyByteBuf buf) {
        return new C2SRide(buf.readUUID());
    }
}
