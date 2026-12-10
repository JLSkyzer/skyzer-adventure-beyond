package fr.eriniumgroup.skyzer.space.city;

import fr.eriniumgroup.skyzer.client.city.CityClientPackets;
import fr.eriniumgroup.skyzer.core.network.PacketRegistrar;
import fr.eriniumgroup.skyzer.core.network.SkyzerNetwork;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Canal {@code skyzer_beyond:city} : annonces et tempête, du serveur vers le client seulement. */
public final class CityNetwork {

    private static final PacketRegistrar REGISTRAR = new PacketRegistrar(SkyzerNetwork.channel("city", "1"));

    public record S2CToast(Component title, Component subtitle, ItemStack icon) {}

    public record S2CStorm(boolean running, int fogDistance) {}

    private CityNetwork() {}

    static void register() {
        REGISTRAR.toClient(S2CToast.class, (m, b) -> {
            b.writeComponent(m.title());
            b.writeComponent(m.subtitle());
            b.writeItem(m.icon());
        }, b -> new S2CToast(b.readComponent(), b.readComponent(), b.readItem()), m -> CityClientPackets.toast(m));
        REGISTRAR.toClient(S2CStorm.class, (m, b) -> {
            b.writeBoolean(m.running());
            b.writeVarInt(m.fogDistance());
        }, b -> new S2CStorm(b.readBoolean(), b.readVarInt()), m -> CityClientPackets.storm(m));
    }

    public static void toast(ServerPlayer p, Component title, Component subtitle, ItemStack icon) {
        REGISTRAR.send(p, new S2CToast(title, subtitle, icon));
    }

    public static void storm(ServerPlayer p, boolean running, int fog) {
        REGISTRAR.send(p, new S2CStorm(running, fog));
    }
}
