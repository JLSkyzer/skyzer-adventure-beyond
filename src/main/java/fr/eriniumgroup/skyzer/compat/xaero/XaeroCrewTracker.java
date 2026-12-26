package fr.eriniumgroup.skyzer.compat.xaero;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.crew.CrewBridge;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.server.ServerStartedEvent;

import java.lang.reflect.Proxy;

/**
 * Coéquipiers sur les cartes de Xaero : son interface publique de suivi, la même dans ses deux mods, appelée par réflexion
 * pour ne pas embarquer leurs jars dans la compilation.
 */
public final class XaeroCrewTracker {

    private XaeroCrewTracker() {}

    public static void onServerStarted(ServerStartedEvent e) {
        register(e.getServer(), "xaero.map.server");
        register(e.getServer(), "xaero.common.server");
    }

    private static void register(MinecraftServer server, String root) {
        try {
            Class<?> data = Class.forName(root + ".MinecraftServerData");
            Class<?> system = Class.forName(root + ".radar.tracker.ISyncedPlayerTrackerSystem");
            Object manager = data.getMethod("getSyncedPlayerTrackerSystemManager").invoke(data.getMethod("get", MinecraftServer.class).invoke(null, server));
            Object crews = Proxy.newProxyInstance(system.getClassLoader(), new Class<?>[]{system}, (self, method, args) -> switch (method.getName()) {
                case "getTrackingLevel" -> CrewBridge.showsPosition((Player) args[0], (Player) args[1]) ? 2 : 0;
                case "isPartySystem" -> true;
                case "equals" -> self == args[0];
                case "hashCode" -> System.identityHashCode(self);
                default -> "Équipages de skyzer_beyond";
            });
            manager.getClass().getMethod("register", String.class, system).invoke(manager, SkyzerBeyond.MOD_ID, crews);
            SkyzerBeyond.LOGGER.info("[Équipages] position des coéquipiers branchée sur {}", root);
        } catch (ClassNotFoundException absent) {
            SkyzerBeyond.LOGGER.debug("[Équipages] {} absent", root);
        } catch (ReflectiveOperationException e) {
            SkyzerBeyond.LOGGER.warn("[Équipages] {} a changé : coéquipiers absents de la carte", root, e);
        }
    }
}
