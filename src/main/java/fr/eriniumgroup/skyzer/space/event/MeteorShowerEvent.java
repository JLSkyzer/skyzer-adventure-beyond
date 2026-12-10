package fr.eriniumgroup.skyzer.space.event;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.Space;
import fr.eriniumgroup.skyzer.space.SpaceConfig;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import fr.eriniumgroup.skyzer.spawn.event.WorldEventRegistry;
import fr.eriniumgroup.skyzer.spawn.event.WorldEventType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** Pluie de météores sur la lune : annonce, durée, tirs dans les seuls chunks déjà chargés. */
public final class MeteorShowerEvent implements WorldEventType {

    public static final String ID = "skyzer_beyond:meteor_shower";
    public static final MeteorShowerEvent INSTANCE = new MeteorShowerEvent();

    private enum Phase { IDLE, WARNING, RUNNING }

    private Phase phase = Phase.IDLE;
    private int ticks;
    private long nextStart;

    private MeteorShowerEvent() {}

    @Override
    public String id() {
        return ID;
    }

    @Override
    public ResourceKey<Level> dimension() {
        return SkyzerDimensions.SKYZER_MOON;
    }

    @Override
    public boolean running() {
        return phase != Phase.IDLE;
    }

    @Override
    public long nextStartTick() {
        return nextStart;
    }

    @Override
    public void start(ServerLevel level) {
        if (phase != Phase.IDLE || !Space.active(level) || targets(level).isEmpty()) {
            return;
        }
        ticks = SpaceConfig.METEOR_WARNING.get();
        phase = Phase.WARNING;
        say(level, "skyzer_beyond.space.meteor.warning");
    }

    private static List<ServerPlayer> targets(ServerLevel level) {
        return level.players().stream().filter(p -> !p.isSpectator() && p.isAlive()).toList();
    }

    private static void say(ServerLevel level, String key) {
        for (ServerPlayer p : level.players()) {
            p.sendSystemMessage(Component.translatable(key));
        }
    }

    private void schedule(MinecraftServer server, long date) {
        nextStart = date;
        MeteorData.get(server).setNextStart(date);
    }

    private void planNext(MinecraftServer server) {
        RandomSource r = server.overworld().random;
        schedule(server, MeteorScheduler.nextStart(server.overworld().getGameTime(),
                SpaceConfig.METEOR_MIN_INTERVAL.get(), SpaceConfig.METEOR_MAX_INTERVAL.get(),
                (a, b) -> a + (long) (r.nextDouble() * (b - a + 1))));
    }

    void tick(MinecraftServer server) {
        ServerLevel moon = server.getLevel(SkyzerDimensions.SKYZER_MOON);
        if (moon == null) {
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
                if (MeteorScheduler.shouldStart(now, nextStart, targets(moon).size())) {
                    start(moon);
                } else {
                    schedule(server, MeteorScheduler.postpone(now));
                }
            }
            return;
        }
        List<ServerPlayer> players = targets(moon);
        if (players.isEmpty()) {
            phase = Phase.IDLE; // personne dans la dimension : rien ne tourne
            planNext(server);
            return;
        }
        if (phase == Phase.WARNING) {
            if (--ticks <= 0) {
                phase = Phase.RUNNING;
                ticks = SpaceConfig.METEOR_DURATION.get();
                say(moon, "skyzer_beyond.space.meteor.start");
            }
            return;
        }
        if (ticks % Math.max(1, 1200 / SpaceConfig.METEORS_PER_MINUTE.get()) == 0) {
            shoot(moon, players.get(moon.random.nextInt(players.size())), moon.random);
        }
        if (--ticks <= 0) {
            phase = Phase.IDLE;
            say(moon, "skyzer_beyond.space.meteor.end");
            planNext(server);
        }
    }

    private static void shoot(ServerLevel level, ServerPlayer near, RandomSource random) {
        int radius = SpaceConfig.METEOR_RADIUS.get();
        int x = near.getBlockX() + random.nextInt(2 * radius + 1) - radius;
        int z = near.getBlockZ() + random.nextInt(2 * radius + 1) - radius;
        if (!level.hasChunk(x >> 4, z >> 4)) {
            return; // jamais de chargement forcé
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        FusioniteMeteor.spawn(level, new BlockPos(x, y, z), random);
    }

    private void reset() {
        phase = Phase.IDLE;
        ticks = 0;
        nextStart = 0;
    }

    @Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
    public static final class Events {

        private static boolean registered;

        private Events() {}

        @SubscribeEvent
        public static void started(ServerStartedEvent e) {
            INSTANCE.reset();
            ServerLevel overworld = e.getServer().overworld();
            if (!Space.active(overworld) || !SpaceConfig.METEOR_ENABLED.get()) {
                return; // espace coupé : l'événement n'apparaît ni au Pylône ni dans les rumeurs
            }
            INSTANCE.nextStart = MeteorData.get(e.getServer()).nextStart();
            if (!registered) {
                WorldEventRegistry.register(INSTANCE);
                registered = true;
            }
        }

        @SubscribeEvent
        public static void stopped(ServerStoppedEvent e) {
            if (registered) {
                WorldEventRegistry.unregister(ID);
                registered = false;
            }
            INSTANCE.reset();
        }

        @SubscribeEvent
        public static void tick(TickEvent.ServerTickEvent e) {
            if (e.phase == TickEvent.Phase.END && registered) {
                INSTANCE.tick(e.getServer());
            }
        }
    }
}
