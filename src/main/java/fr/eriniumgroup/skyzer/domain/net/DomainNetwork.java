package fr.eriniumgroup.skyzer.domain.net;

import fr.eriniumgroup.skyzer.client.domain.DomainClientPackets;
import fr.eriniumgroup.skyzer.core.network.PacketRegistrar;
import fr.eriniumgroup.skyzer.core.network.SkyzerNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.List;

/** Canal {@code skyzer_beyond:domain} : du serveur vers le client seulement. */
public final class DomainNetwork {

    private static final PacketRegistrar REGISTRAR = new PacketRegistrar(SkyzerNetwork.channel("domain", "1"));

    /** Domaines proches, dans la dimension du joueur ; remplace tout ce que le client savait. */
    public record S2CAreas(ResourceLocation dim, List<DomainArea> areas) {}

    /** Contour visé Balise en main ; {@code shown} faux : plus rien à montrer. */
    public record S2CPreview(boolean shown, int chunkX, int chunkZ, boolean ok) {}

    /** Montrer ou cacher les frontières ({@code /domaine contour}). */
    public record S2CToggleBorders() {}

    private DomainNetwork() {}

    public static void register() {
        REGISTRAR.toClient(S2CAreas.class, (m, b) -> {
            b.writeResourceLocation(m.dim());
            b.writeCollection(m.areas(), (buf, a) -> a.write(buf));
        }, b -> new S2CAreas(b.readResourceLocation(), b.readList(DomainArea::read)), m -> DomainClientPackets.areas(m));
        REGISTRAR.toClient(S2CPreview.class, (m, b) -> {
            b.writeBoolean(m.shown());
            b.writeVarInt(m.chunkX());
            b.writeVarInt(m.chunkZ());
            b.writeBoolean(m.ok());
        }, b -> new S2CPreview(b.readBoolean(), b.readVarInt(), b.readVarInt(), b.readBoolean()), m -> DomainClientPackets.preview(m));
        REGISTRAR.toClient(S2CToggleBorders.class, (m, b) -> {}, b -> new S2CToggleBorders(), m -> DomainClientPackets.toggleBorders());
    }

    public static void areas(ServerPlayer p, List<DomainArea> areas) {
        REGISTRAR.send(p, new S2CAreas(p.level().dimension().location(), areas));
    }

    public static void preview(ServerPlayer p, @Nullable BlockPos at, boolean ok) {
        REGISTRAR.send(p, at == null ? new S2CPreview(false, 0, 0, false) : new S2CPreview(true, at.getX() >> 4, at.getZ() >> 4, ok));
    }

    public static void toggleBorders(ServerPlayer p) {
        REGISTRAR.send(p, new S2CToggleBorders());
    }
}
