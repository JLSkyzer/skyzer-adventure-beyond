package fr.eriniumgroup.skyzer.world.guardian.arena;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.objective.QuestEvent;
import fr.eriniumgroup.skyzer.chronicles.tracking.QuestEvents;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.world.WorldFlags;
import fr.eriniumgroup.skyzer.world.entity.ai.TickThrottle;
import fr.eriniumgroup.skyzer.world.guardian.GuardianConfig;
import fr.eriniumgroup.skyzer.world.guardian.GuardianContent;
import fr.eriniumgroup.skyzer.world.guardian.GuardianEntity;
import fr.eriniumgroup.skyzer.world.guardian.GuardianFight;
import fr.eriniumgroup.skyzer.world.guardian.GuardianLoot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Cœur d'arène : travaille une fois par seconde. Le Gardien et le combat ne sont jamais sauvegardés : après un
 * redémarrage ou un déchargement de chunk, une arène « en combat » redevient prête, sans butin.
 */
public final class ArenaCoreBlockEntity extends OwnedBlockEntity {

    private static final int STEP = 20;

    private final TickThrottle throttle = new TickThrottle(STEP);
    @Nullable
    private GuardianEntity guardian;
    @Nullable
    private GuardianFight fight;
    private int emptyTicks;
    private boolean checked;

    public ArenaCoreBlockEntity(BlockPos pos, BlockState state) {
        super(GuardianContent.ARENA_CORE_ENTITY.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ArenaCoreBlockEntity be) {
        long now = level.getGameTime();
        if (be.throttle.ready(now)) {
            be.step((ServerLevel) level, now);
        }
    }

    @Nullable
    public GuardianEntity guardian() {
        return guardian;
    }

    public SkyzerOrder order() {
        return getBlockState().getValue(ArenaCoreBlock.FAMILY).order();
    }

    private ArenaRegistry registry(ServerLevel level) {
        return ArenaRegistry.get(level.getServer());
    }

    private ArenaRegistry.ArenaInfo info(ServerLevel level) {
        ArenaRegistry r = registry(level);
        return r.get(level.dimension(), worldPosition).filter(a -> a.order() == order()).orElseGet(() -> {
            ArenaRegistry.ArenaInfo fresh = new ArenaRegistry.ArenaInfo(level.dimension(), worldPosition, order(),
                    ArenaState.READY, 0);
            r.register(fresh);
            return fresh;
        });
    }

    private void setState(ServerLevel level, ArenaState state, long until) {
        registry(level).setState(level.dimension(), worldPosition, state, until);
    }

    private void step(ServerLevel level, long now) {
        ArenaRegistry.ArenaInfo info = info(level);
        if (!checked) {
            checked = true;
            if (info.state() == ArenaState.ACTIVE && fight == null) {
                setState(level, ArenaState.READY, 0);
                return;
            }
        }
        // en Paisible, les coups d'un monstre ne blessent pas : le butin serait offert
        boolean peaceful = level.getDifficulty() == Difficulty.PEACEFUL;
        switch (info.state()) {
            case READY -> {
                if (!peaceful && enabled() && !players(level, GuardianConfig.ARENA_RADIUS.get()).isEmpty()) {
                    awaken(level);
                }
            }
            case ACTIVE -> {
                if (peaceful) {
                    abort();
                } else {
                    fightStep(level);
                }
            }
            case COOLDOWN -> cooldownStep(level, now, info.cooldownUntil());
        }
    }

    private static boolean enabled() {
        return WorldFlags.enabled(WorldFlags.GUARDIANS) && GuardianConfig.ENABLED.get();
    }

    /** Joueurs réels, ni créatifs ni spectateurs, vivants, dans le rayon. */
    private List<ServerPlayer> players(ServerLevel level, double radius) {
        Vec3 c = Vec3.atBottomCenterOf(worldPosition);
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (Guard.realPlayer(p) && p.isAlive() && !p.isCreative() && !p.isSpectator()
                    && p.distanceToSqr(c) <= radius * radius) {
                out.add(p);
            }
        }
        return out;
    }

    private void awaken(ServerLevel level) {
        GuardianEntity g = GuardianContent.type(order()).create(level);
        if (g == null) {
            return;
        }
        g.moveTo(worldPosition.getX() + 0.5, worldPosition.getY() + g.spawnHeight(), worldPosition.getZ() + 0.5, 0, 0);
        g.finalizeSpawn(level, level.getCurrentDifficultyAt(worldPosition), MobSpawnType.EVENT, null, null);
        g.bindArena(worldPosition);
        if (!level.addFreshEntity(g)) {
            return;
        }
        guardian = g;
        emptyTicks = 0;
        fight = new GuardianFight(g, GuardianLoot.settings(g));
        fight.tick(level, worldPosition);
        setState(level, ArenaState.ACTIVE, 0);
        level.playSound(null, worldPosition, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.0F, 0.7F);
        announce(level, Texts.tr("guardian.awaken", g.getDisplayName()));
    }

    private void fightStep(ServerLevel level) {
        if (guardian == null || fight == null || guardian.isRemoved()) {
            abort();
            return;
        }
        if (players(level, GuardianConfig.ARENA_RADIUS.get()).isEmpty()) {
            guardian.setDormant(true);
            emptyTicks += STEP;
            if (emptyTicks >= GuardianConfig.RESET_AFTER_EMPTY_TICKS.get()) {
                abort();
                return;
            }
        } else {
            emptyTicks = 0;
            guardian.setDormant(false);
        }
        fight.tick(level, worldPosition);
    }

    private void cooldownStep(ServerLevel level, long now, long until) {
        if (now >= until) {
            setState(level, ArenaState.READY, 0);
            announce(level, Texts.tr("guardian.rearmed"));
            return;
        }
        if (level.hasNearbyAlivePlayer(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), 32)) {
            level.sendParticles(ParticleTypes.ENCHANT, worldPosition.getX() + 0.5, worldPosition.getY() + 1.2,
                    worldPosition.getZ() + 0.5, 8, 0.3, 0.2, 0.3, 0.02);
        }
    }

    private void announce(ServerLevel level, Component message) {
        for (ServerPlayer p : players(level, GuardianConfig.ARENA_RADIUS.get())) {
            p.sendSystemMessage(message);
        }
    }

    /** Appelé par le Gardien à sa mort : butin, victoires, délai de réarmement. */
    public void onGuardianDeath(GuardianEntity dead) {
        if (dead != guardian || fight == null || !(level instanceof ServerLevel server)) {
            return;
        }
        List<UUID> rewarded = fight.finish(server);
        fight = null;
        guardian = null;
        SkyzerOrder order = order();
        ArenaRegistry registry = registry(server);
        long now = System.currentTimeMillis();
        for (UUID id : rewarded) {
            ServerPlayer p = server.getServer().getPlayerList().getPlayer(id);
            String name = p != null ? p.getGameProfile().getName() : server.getServer().getProfileCache() == null ? "?"
                    : server.getServer().getProfileCache().get(id).map(g -> g.getName()).orElse("?");
            registry.recordVictory(order, id, name, now);
            QuestEvents.fire(p, QuestEvent.GUARDIAN_DEFEATED);
        }
        setState(server, ArenaState.COOLDOWN, server.getGameTime() + GuardianConfig.REARM_DELAY_TICKS.get());
        announce(server, Texts.tr("guardian.defeated", dead.getDisplayName()));
        SkyzerBeyond.LOGGER.info("skyzer_beyond.guardian.defeated order={} pos={} participants={}", order.id(),
                worldPosition.toShortString(), rewarded.size());
    }

    /** Retire le Gardien sans butin ; l'arène redevient prête. */
    public void abort() {
        boolean fighting = fight != null || guardian != null;
        if (fight != null) {
            fight.discard();
            fight = null;
        }
        if (guardian != null) {
            guardian.discard();
            guardian = null;
        }
        emptyTicks = 0;
        if (fighting && level instanceof ServerLevel server) {
            setState(server, ArenaState.READY, 0);
        }
    }

    /** Remet l'arène en attente, délai compris (commande du staff). */
    public void reset() {
        abort();
        if (level instanceof ServerLevel server) {
            setState(server, ArenaState.READY, 0);
        }
    }

    @Override
    public void setRemoved() {
        // déchargement de chunk : le Gardien resterait sans maître
        if (level instanceof ServerLevel server && server.getServer().isSameThread()) {
            abort();
        }
        super.setRemoved();
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        checked = false;
        throttle.reset();
    }
}
