package fr.eriniumgroup.skyzer.world.miniboss;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.rtp.ClaimCheck;
import fr.eriniumgroup.skyzer.protection.zone.ZoneService;
import fr.eriniumgroup.skyzer.world.WorldFlags;
import fr.eriniumgroup.skyzer.world.fauna.FaunaConfig;
import fr.eriniumgroup.skyzer.world.fauna.FaunaSpawnRules;
import fr.eriniumgroup.skyzer.world.guardian.ApproxDirection;
import fr.eriniumgroup.skyzer.world.ruin.RuinRestoredEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Éveils, annonce et nettoyage des mini-boss. Ne génère jamais de terrain : un point d'apparition hors des chunks
 * chargés est abandonné.
 */
public final class MiniBossDirector {

    private static final int HOUSEKEEPING = 100;
    private static final int HERALD_DELAY = 200;
    private static final double PRESENCE_RANGE = 128;
    private static final int MAX_PENDING = 32;

    private record Pending(long at, ServerLevel level, BoundingBox box) {
    }

    private static final Map<UUID, Long> EMPTY_SINCE = new HashMap<>();
    private static final List<Pending> HERALDS = new ArrayList<>();

    private MiniBossDirector() {}

    private static boolean spawning() {
        return WorldFlags.enabled(WorldFlags.FAUNA) && FaunaConfig.read(MiniBossConfig.ENABLED, false);
    }

    // ---------------------------------------------------------------- suivi des entités

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent e) {
        if (!(e.getEntity() instanceof MiniBossEntity boss) || !(e.getLevel() instanceof ServerLevel level)) {
            return;
        }
        MiniBossRegistry registry = MiniBossRegistry.get(level.getServer());
        if (e.loadedFromDisk()) {
            if (!registry.contains(boss.getUUID())) {
                // abandonné pendant qu'il était déchargé : il ne revient pas
                e.setCanceled(true);
            }
        } else if (!registry.contains(boss.getUUID())) {
            registry.add(new MiniBossRegistry.Active(boss.getUUID(), boss.kind(), level.dimension(),
                    boss.blockPosition().immutable(), level.getServer().overworld().getGameTime()));
        }
    }

    @SubscribeEvent
    public static void onBossTick(LivingEvent.LivingTickEvent e) {
        if (e.getEntity() instanceof MiniBossEntity boss && boss.level() instanceof ServerLevel level
                && boss.tickCount % HOUSEKEEPING == 0) {
            MiniBossRegistry.get(level.getServer()).move(boss.getUUID(), boss.blockPosition());
        }
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent e) {
        EMPTY_SINCE.clear();
        HERALDS.clear();
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = e.getServer();
        long now = server.overworld().getGameTime();
        if (!HERALDS.isEmpty()) {
            for (Iterator<Pending> it = HERALDS.iterator(); it.hasNext(); ) {
                Pending p = it.next();
                if (now >= p.at()) {
                    it.remove();
                    herald(p.level(), p.box());
                }
            }
        }
        if (now % HOUSEKEEPING == 0) {
            housekeeping(server, now);
        }
        if (spawning() && now % Math.max(20, FaunaConfig.read(MiniBossConfig.CHECK_INTERVAL_TICKS, 600)) == 0) {
            check(server, now);
        }
    }

    /** Retire les mini-boss abandonnés ou trop vieux. */
    public static void housekeeping(MinecraftServer server, long now) {
        MiniBossRegistry registry = MiniBossRegistry.get(server);
        long lifetime = FaunaConfig.read(MiniBossConfig.MAX_LIFETIME_TICKS, 48_000);
        long abandon = FaunaConfig.read(MiniBossConfig.DESPAWN_AFTER_EMPTY_TICKS, 6_000);
        for (MiniBossRegistry.Active a : registry.active()) {
            ServerLevel level = server.getLevel(a.dim());
            Entity entity = level == null ? null : level.getEntity(a.entity());
            BlockPos pos = entity == null ? a.pos() : entity.blockPosition();
            boolean watched = level != null && level.players().stream().anyMatch(p -> Guard.realPlayer(p)
                    && !p.isSpectator() && p.blockPosition().closerThan(pos, PRESENCE_RANGE));
            if (watched) {
                EMPTY_SINCE.remove(a.entity());
            } else {
                EMPTY_SINCE.putIfAbsent(a.entity(), now);
            }
            Long since = EMPTY_SINCE.get(a.entity());
            if (now - a.spawnTick() > lifetime || since != null && now - since >= abandon) {
                // hors du registre : s'il est déchargé, il sera refusé à son retour
                registry.remove(a.entity());
                EMPTY_SINCE.remove(a.entity());
                if (entity != null) {
                    entity.discard();
                }
            }
        }
    }

    /** Oublie l'attente d'un mini-boss (essais). */
    public static void resetForTests() {
        EMPTY_SINCE.clear();
        HERALDS.clear();
    }

    // ---------------------------------------------------------------- éveils

    private static void check(MinecraftServer server, long now) {
        ServerLevel level = server.overworld();
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (!Guard.realPlayer(player) || !player.isAlive() || player.isCreative() || player.isSpectator()) {
                continue;
            }
            RandomSource random = level.getRandom();
            if (random.nextDouble() < FaunaConfig.read(MiniBossConfig.BRAMBLE_CHANCE, 0.02)
                    && trySpawn(level, player, MiniBossKind.RUPTURE_BRAMBLE, now) != null) {
                continue;
            }
            if (random.nextDouble() < FaunaConfig.read(MiniBossConfig.AUTOMATON_CHANCE, 0.015)) {
                trySpawn(level, player, MiniBossKind.ROGUE_AUTOMATON, now);
            }
        }
    }

    /** Zone du serveur, ou Domaine dans ce chunk ou un chunk voisin. */
    private static boolean guarded(ServerLevel level, BlockPos at) {
        if (ZoneService.get(level.getServer()).isProtected(level, at)) {
            return true;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (ClaimCheck.current().isClaimed(level.dimension(), new ChunkPos((at.getX() >> 4) + dx, (at.getZ() >> 4) + dz))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static double nearestBoss(MiniBossRegistry registry, ResourceKey<Level> dim, BlockPos at) {
        double best = Double.MAX_VALUE;
        for (MiniBossRegistry.Active a : registry.active()) {
            if (a.dim() == dim) {
                double dx = a.pos().getX() - at.getX();
                double dz = a.pos().getZ() - at.getZ();
                best = Math.min(best, Math.sqrt(dx * dx + dz * dz));
            }
        }
        return best;
    }

    private static double fromSpawn(ServerLevel level, BlockPos at) {
        BlockPos spawn = level.getSharedSpawnPos();
        double dx = at.getX() - spawn.getX();
        double dz = at.getZ() - spawn.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    @Nullable
    private static MiniBossEntity trySpawn(ServerLevel level, ServerPlayer player, MiniBossKind kind, long now) {
        RandomSource random = level.getRandom();
        double angle = random.nextDouble() * Math.PI * 2;
        double distance = 32 + random.nextInt(33);
        int x = (int) Math.floor(player.getX() + Math.cos(angle) * distance);
        int z = (int) Math.floor(player.getZ() + Math.sin(angle) * distance);
        if (!level.hasChunkAt(new BlockPos(x, level.getMinBuildHeight(), z))) {
            return null;
        }
        BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        MiniBossRegistry registry = MiniBossRegistry.get(level.getServer());
        var biome = level.getBiome(at);
        boolean night = true;
        boolean biomeOk;
        if (kind == MiniBossKind.RUPTURE_BRAMBLE) {
            night = FaunaSpawnRules.isNightTime(level.getDayTime());
            biomeOk = biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_JUNGLE) || biome.is(BiomeTags.IS_TAIGA);
        } else {
            biomeOk = biome.is(BiomeTags.IS_MOUNTAIN) || biome.is(BiomeTags.IS_BADLANDS);
        }
        Long last = registry.lastSpawnFor(player.getUUID());
        if (!MiniBossRules.eligible(night, biomeOk, guarded(level, at),
                fromSpawn(level, at), FaunaConfig.read(MiniBossConfig.MIN_DISTANCE_FROM_SPAWN, 512),
                registry.active().size(), FaunaConfig.read(MiniBossConfig.MAX_ACTIVE, 3),
                last == null ? Long.MAX_VALUE : now - last,
                FaunaConfig.read(MiniBossConfig.PLAYER_COOLDOWN_TICKS, 24_000),
                nearestBoss(registry, level.dimension(), at))) {
            return null;
        }
        MiniBossEntity boss = spawn(level, at, kind);
        if (boss != null) {
            registry.setLastSpawnFor(player.getUUID(), now);
        }
        return boss;
    }

    /** Pose un mini-boss en {@code at} et l'annonce ; {@code null} si la place ou une règle le refuse. */
    @Nullable
    public static MiniBossEntity spawn(ServerLevel level, BlockPos at, MiniBossKind kind) {
        if (guarded(level, at)) {
            return null;
        }
        MiniBossEntity boss = MiniBossContent.type(kind).create(level);
        if (boss == null) {
            return null;
        }
        boss.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
        if (!level.noCollision(boss)) {
            return null;
        }
        ForgeEventFactory.onFinalizeSpawn(boss, level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null, null);
        if (boss.isSpawnCancelled() || !level.addFreshEntity(boss)) {
            return null;
        }
        announce(level, boss);
        return boss;
    }

    private static void announce(ServerLevel level, MiniBossEntity boss) {
        if (!FaunaConfig.read(MiniBossConfig.ANNOUNCE, true)) {
            return;
        }
        int radius = FaunaConfig.read(MiniBossConfig.ANNOUNCE_RADIUS, 256);
        for (ServerPlayer p : level.players()) {
            double dx = boss.getX() - p.getX();
            double dz = boss.getZ() - p.getZ();
            double d = Math.sqrt(dx * dx + dz * dz);
            if (Guard.realPlayer(p) && (radius == 0 || d <= radius)) {
                p.sendSystemMessage(Texts.tr("miniboss.announce", boss.getDisplayName(),
                        ApproxDirection.roundDistance(d, 10),
                        Component.translatable(ApproxDirection.eightWind(dx, dz))));
            }
        }
    }

    // ---------------------------------------------------------------- Héraut

    @SubscribeEvent
    public static void onRestored(RuinRestoredEvent e) {
        if (spawning() && HERALDS.size() < MAX_PENDING
                && e.level().getRandom().nextDouble() < FaunaConfig.read(MiniBossConfig.HERALD_CHANCE, 0.35)) {
            HERALDS.add(new Pending(e.level().getServer().overworld().getGameTime() + HERALD_DELAY, e.level(), e.box()));
        }
    }

    private static void herald(ServerLevel level, BoundingBox box) {
        BlockPos center = box.getCenter();
        if (level.getDifficulty() == Difficulty.PEACEFUL || !level.hasChunkAt(center)
                || MiniBossRegistry.get(level.getServer()).active().size() >= FaunaConfig.read(MiniBossConfig.MAX_ACTIVE, 3)
                || level.players().stream().noneMatch(p -> Guard.realPlayer(p) && p.isAlive() && !p.isSpectator()
                && p.blockPosition().closerThan(center, 64))) {
            return;
        }
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center.getX(), center.getZ());
        // il vole : quelques blocs au-dessus du toit de la ruine
        spawn(level, new BlockPos(center.getX(), ground + 3, center.getZ()), MiniBossKind.RUPTURE_HERALD);
    }
}
