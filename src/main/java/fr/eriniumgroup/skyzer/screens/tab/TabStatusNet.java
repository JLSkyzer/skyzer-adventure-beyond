package fr.eriniumgroup.skyzer.screens.tab;

import fr.eriniumgroup.skyzer.core.network.PacketRegistrar;
import fr.eriniumgroup.skyzer.core.network.SkyzerNetwork;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.crew.Crew;
import fr.eriniumgroup.skyzer.crew.CrewConfig;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.essentials.inspect.InspectEvents;
import fr.eriniumgroup.skyzer.essentials.util.Hidden;
import fr.eriniumgroup.skyzer.screens.ScreensServerConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** Demandé par le client une fois par seconde tant que la liste des joueurs est ouverte. */
public final class TabStatusNet {

    private static final int MIN_TICKS = 10;
    private static final int TICKS_PER_HOUR = 20 * 3600;

    public record Request() {}

    private static final Map<UUID, Integer> LAST = new ConcurrentHashMap<>();
    private static PacketRegistrar packets;
    private static volatile Consumer<TabStatus> clientSink = s -> {};

    private TabStatusNet() {}

    public static void init() {
        packets = new PacketRegistrar(SkyzerNetwork.channel("tab", "1"));
        packets.toServer(Request.class, (m, b) -> {}, b -> new Request(), (m, p) -> handle(p));
        packets.toClient(TabStatus.class, TabStatus::encode, TabStatus::decode, m -> clientSink.accept(m));
    }

    public static void setClientSink(Consumer<TabStatus> sink) {
        clientSink = sink;
    }

    public static void requestFromClient() {
        packets.sendToServer(new Request());
    }

    private static void handle(ServerPlayer p) {
        int now = p.server.getTickCount();
        Integer last = LAST.get(p.getUUID());
        if (!ScreensServerConfig.enabled() || last != null && now >= last && now - last < MIN_TICKS) {
            return;
        }
        LAST.put(p.getUUID(), now);
        packets.send(p, of(p));
    }

    public static void forget(UUID player) {
        LAST.remove(player);
    }

    /** Un joueur invisible n'y figure que pour ceux qui ont le droit de le voir. */
    public static TabStatus of(ServerPlayer viewer) {
        MinecraftServer server = viewer.server;
        CrewService crews = CrewConfig.enabled() ? CrewService.get(server) : null;
        List<TabStatus.Player> players = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p != viewer && Hidden.isHidden(p) && !InspectEvents.canSeeHidden(viewer)) {
                continue;
            }
            Crew crew = crews == null ? null : crews.of(p.getUUID()).orElse(null);
            players.add(new TabStatus.Player(p.getUUID(), p.level().dimension().location(), p.experienceLevel,
                    p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) / TICKS_PER_HOUR,
                    crew == null ? "" : crew.tag(), crew == null ? 0 : crew.crest().textColor(), crew == null ? null : crew.crest()));
        }
        boolean load = ScreensServerConfig.showsLoad() || Perms.isStaff(viewer);
        List<TabStatus.World> worlds = new ArrayList<>();
        if (load) {
            for (ServerLevel level : server.getAllLevels()) {
                worlds.add(new TabStatus.World(level.dimension().location(), millis(server.getTickTime(level.dimension()))));
            }
            // au dixième, comme à l'écran : les mondes au repos gardent leur ordre au lieu de danser
            worlds.sort(Comparator.comparingInt((TabStatus.World w) -> Math.round(w.tickMs() * 10)).reversed());
        }
        return new TabStatus(server.getMaxPlayers(), load ? server.getAverageTickTime() : -1, players, worlds);
    }

    /** Moyenne des 100 derniers tours, en millisecondes. */
    static float millis(long[] nanos) {
        if (nanos == null || nanos.length == 0) {
            return 0;
        }
        long sum = 0;
        for (long n : nanos) {
            sum += n;
        }
        return sum / (float) nanos.length / 1_000_000f;
    }
}
