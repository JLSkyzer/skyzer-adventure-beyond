package fr.eriniumgroup.skyzer.space.city.event;

import fr.eriniumgroup.skyzer.space.city.quarter.CityState;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import fr.eriniumgroup.skyzer.spawn.event.WorldEventType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

import java.util.List;

/** Tronc commun : au repos, annonce, en cours. Date sauvegardée ; rien ne tourne sans joueur dans la Cité. */
abstract class CityEvent implements WorldEventType {

    private enum Phase { IDLE, WARNING, RUNNING }

    private Phase phase = Phase.IDLE;
    protected int ticks;
    private long nextStart;

    protected abstract boolean enabled();

    protected abstract long minInterval();

    protected abstract long maxInterval();

    protected abstract int warning();

    protected abstract int duration();

    protected void began(ServerLevel city, List<ServerPlayer> players) {}

    protected void running(ServerLevel city, List<ServerPlayer> players) {}

    protected void ended(MinecraftServer server) {}

    @Override
    public ResourceKey<Level> dimension() {
        return SkyzerDimensions.FROZEN_CITY;
    }

    @Override
    public boolean running() {
        return phase != Phase.IDLE;
    }

    /** Vrai pendant la phase active (pas pendant l'annonce). */
    public boolean active() {
        return phase == Phase.RUNNING;
    }

    @Override
    public long nextStartTick() {
        return nextStart;
    }

    private String key(String step) {
        return "skyzer_beyond.city." + id().substring(id().indexOf(':') + 1) + "." + step;
    }

    private void say(ServerLevel city, String step) {
        for (ServerPlayer p : city.players()) {
            p.sendSystemMessage(Component.translatable(key(step)));
        }
    }

    private static List<ServerPlayer> targets(ServerLevel city) {
        return city.players().stream().filter(p -> !p.isSpectator() && p.isAlive()).toList();
    }

    @Override
    public void start(ServerLevel level) {
        if (phase != Phase.IDLE || !enabled() || level.dimension() != dimension() || targets(level).isEmpty()) {
            return;
        }
        ticks = warning();
        phase = Phase.WARNING;
        say(level, "warning");
    }

    private void schedule(MinecraftServer server, long date) {
        nextStart = date;
        CityState.get(server).setNextEvent(id(), date);
    }

    private void planNext(MinecraftServer server) {
        RandomSource r = server.overworld().random;
        schedule(server, CityEventScheduler.next(server.overworld().getGameTime(), minInterval(), maxInterval(),
                (a, b) -> a + (long) (r.nextDouble() * (b - a + 1))));
    }

    void load(MinecraftServer server) {
        reset();
        nextStart = CityState.get(server).nextEvent(id());
    }

    void reset() {
        phase = Phase.IDLE;
        ticks = 0;
        nextStart = 0;
    }

    /** Appelé chaque tick serveur. */
    void tick(MinecraftServer server) {
        ServerLevel city = server.getLevel(dimension());
        if (city == null) {
            return;
        }
        long now = server.overworld().getGameTime();
        if (phase == Phase.IDLE) {
            if (now % 20 != 0) {
                return;
            }
            if (nextStart <= 0) {
                planNext(server);
            } else if (now >= nextStart) {
                if (CityEventScheduler.shouldStart(now, nextStart, targets(city).size(), enabled())) {
                    start(city);
                } else {
                    schedule(server, CityEventScheduler.postpone(now));
                }
            }
            return;
        }
        List<ServerPlayer> players = targets(city);
        if (players.isEmpty()) {
            finish(server);
            return;
        }
        if (phase == Phase.WARNING) {
            if (--ticks <= 0) {
                phase = Phase.RUNNING;
                ticks = duration();
                say(city, "start");
                began(city, players);
            }
            return;
        }
        running(city, players);
        if (--ticks <= 0) {
            say(city, "end");
            finish(server);
        }
    }

    private void finish(MinecraftServer server) {
        boolean wasRunning = phase == Phase.RUNNING;
        phase = Phase.IDLE;
        if (wasRunning) {
            ended(server);
        }
        planNext(server);
    }
}
