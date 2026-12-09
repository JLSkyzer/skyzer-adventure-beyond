package fr.eriniumgroup.skyzer.sceau;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.persistence.WorldPaths;
import fr.eriniumgroup.skyzer.sceau.account.AccountStore;
import fr.eriniumgroup.skyzer.sceau.policy.IpGuard;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** État du Sceau côté serveur : comptes, verrous par IP. Ouvert au démarrage du serveur, vidé à son arrêt. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class SceauState {

    private static SceauState instance;

    private final AccountStore accounts;
    private final IpGuard ipGuard;
    private final ExecutorService io;

    private SceauState(AccountStore accounts, IpGuard ipGuard, ExecutorService io) {
        this.accounts = accounts;
        this.ipGuard = ipGuard;
        this.io = io;
    }

    private static ExecutorService newIo() {
        return Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "skyzer-sceau-io");
            t.setDaemon(true);
            return t;
        });
    }

    public static synchronized SceauState get() {
        if (instance == null) {
            throw new IllegalStateException("Sceau : état non ouvert (serveur non démarré)");
        }
        return instance;
    }

    public static synchronized boolean isOpen() {
        return instance != null;
    }

    /** Réservé aux tests : un état sur un dossier temporaire, exécuteur synchrone. */
    public static synchronized SceauState openForTest(Path dir) {
        instance = new SceauState(AccountStore.open(dir.resolve("accounts.json"), Runnable::run),
                new IpGuard(System::currentTimeMillis, SceauConfig.rules()), null);
        return instance;
    }

    public AccountStore accounts() {
        return accounts;
    }

    public IpGuard ipGuard() {
        return ipGuard;
    }

    /** Vrai si le Sceau s'applique à cette connexion (jamais en mémoire : solo, hôte LAN). */
    public static boolean activeFor(MinecraftServer server, Connection c) {
        if (!SceauConfig.ENABLED.get() || c.isMemoryConnection()) {
            return false;
        }
        return SceauConfig.MODE.get() == SceauConfig.Mode.ALWAYS || (server.isDedicatedServer() && !server.usesAuthentication());
    }

    public static String ipOf(Connection c) {
        return c.getRemoteAddress() instanceof InetSocketAddress a && a.getAddress() != null ? a.getAddress().getHostAddress() : "?";
    }

    @SubscribeEvent
    public static void onStarting(ServerStartingEvent e) {
        synchronized (SceauState.class) {
            ExecutorService io = newIo();
            Path file = WorldPaths.of(e.getServer(), "sceau").resolve("accounts.json");
            instance = new SceauState(AccountStore.open(file, io), new IpGuard(System::currentTimeMillis, SceauConfig.rules()), io);
        }
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent e) {
        synchronized (SceauState.class) {
            if (instance != null) {
                instance.accounts.flush();
                if (instance.io != null) {
                    instance.io.shutdown();
                }
                instance = null;
            }
        }
    }
}
