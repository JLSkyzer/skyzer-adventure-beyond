package fr.eriniumgroup.skyzer.space;

import fr.eriniumgroup.skyzer.client.space.ClientEquipmentCache;
import fr.eriniumgroup.skyzer.core.network.PacketRegistrar;
import fr.eriniumgroup.skyzer.core.network.SkyzerNetwork;
import fr.eriniumgroup.skyzer.space.equipment.Appearance;
import fr.eriniumgroup.skyzer.space.equipment.MobilityServer;
import fr.eriniumgroup.skyzer.space.equipment.SpaceEquipmentMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.List;

/** Canal {@code skyzer_beyond:space}. Le client n'envoie que des intentions. */
public final class SpaceNetwork {

    private static final SimpleChannel CHANNEL = SkyzerNetwork.channel("space", "2");
    public static final PacketRegistrar REGISTRAR = new PacketRegistrar(CHANNEL);

    /** Espace actif sur ce serveur. */
    public record S2CState(boolean active) {}

    /**
     * {@code full} : les onze cases (propriétaire) ; sinon les quatre pièces visibles. {@code gear} : ce qui se dessine
     * en plus ({@code EquipmentRules.GEAR_*}), sans livrer le contenu des autres cases.
     */
    public record S2CEquipment(int entityId, boolean full, List<ItemStack> stacks, Appearance appearance, byte flags,
                               byte gear) {}

    public record C2SOpenEquipment() {}

    public record C2SMobility(byte action) {}

    private SpaceNetwork() {}

    static void register() {
        REGISTRAR.toClient(S2CState.class, (m, b) -> b.writeBoolean(m.active()), b -> new S2CState(b.readBoolean()),
                m -> ClientEquipmentCache.state(m.active()));
        REGISTRAR.toClient(S2CEquipment.class, SpaceNetwork::encode, SpaceNetwork::decode,
                m -> ClientEquipmentCache.accept(m));
        REGISTRAR.toServer(C2SOpenEquipment.class, (m, b) -> {}, b -> new C2SOpenEquipment(),
                (m, p) -> SpaceEquipmentMenu.open(p));
        REGISTRAR.toServer(C2SMobility.class, (m, b) -> b.writeByte(m.action()), b -> new C2SMobility(b.readByte()),
                (m, p) -> MobilityServer.handle(p, m.action()));
    }

    private static void encode(S2CEquipment m, FriendlyByteBuf b) {
        b.writeVarInt(m.entityId());
        b.writeBoolean(m.full());
        b.writeVarInt(m.stacks().size());
        m.stacks().forEach(b::writeItem);
        b.writeEnum(m.appearance());
        b.writeByte(m.flags());
        b.writeByte(m.gear());
    }

    private static S2CEquipment decode(FriendlyByteBuf b) {
        int id = b.readVarInt();
        boolean full = b.readBoolean();
        int size = Math.max(0, Math.min(16, b.readVarInt()));
        List<ItemStack> stacks = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            stacks.add(b.readItem());
        }
        return new S2CEquipment(id, full, stacks, b.readEnum(Appearance.class), b.readByte(), b.readByte());
    }

    public static void sendTracking(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> player), message);
    }
}
