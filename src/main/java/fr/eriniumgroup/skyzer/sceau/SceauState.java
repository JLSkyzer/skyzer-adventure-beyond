package fr.eriniumgroup.skyzer.sceau;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.persistence.WorldPaths;
import fr.eriniumgroup.skyzer.sceau.account.AccountStore;
import fr.eriniumgroup.skyzer.sceau.policy.IpGuard;
import fr.eriniumgroup.skyzer.sceau.policy.NamePolicy;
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
    /** Échecs par compte, venus d'adresses que son propriétaire n'utilise pas : changer d'adresse n'aide pas à deviner. */
    private final IpGuard accountGuard;
    private final ExecutorService io;

    private SceauState(AccountStore accounts, IpGuard ipGuard, ExecutorService io) {
        this.accounts = accounts;
        this.ipGuard = ipGuard;
        this.accountGuard = new IpGuard(System::currentTimeMillis, SceauConfig.rules());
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
            throw new IllegalStateException("Sceau: state not open (server not started)");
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

    private boolean foreign(String ip, String name) {
        return accounts.byName(name).map(a -> !a.lastIp().equals(ip)).orElse(false);
    }

    /** Verrou qui empêche cette adresse d'essayer ce compte : le sien, ou celui du compte si l'adresse lui est inconnue. */
    public IpGuard.Status lock(String ip, String name) {
        IpGuard.Status byIp = ipGuard.status(ip);
        return byIp.locked() || !foreign(ip, name) ? byIp : accountGuard.status(NamePolicy.key(name));
    }

    /** Vrai s'il faut couper : l'adresse ou le compte vient de se verrouiller. */
    public boolean failed(String ip, String name) {
        String key = NamePolicy.key(name);
        boolean byIp = ipGuard.recordFailure(ip, key);
        return foreign(ip, name) && accountGuard.recordFailure(key, key) || byIp;
    }

    public void succeeded(String ip, String name) {
        ipGuard.recordSuccess(ip, NamePolicy.key(name));
    }

    /** Le staff a remis ce compte à zéro : son propriétaire peut entrer d'où il veut avec son code. */
    public void unlock(String name) {
        accountGuard.forget(NamePolicy.key(name));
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
