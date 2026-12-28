package fr.eriniumgroup.skyzer.essentials.teleport;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.EssentialsConfig;
import fr.eriniumgroup.skyzer.essentials.EssentialsPermissions;
import fr.eriniumgroup.skyzer.essentials.combat.CombatTag;
import fr.eriniumgroup.skyzer.essentials.player.PlayerRecords;
import fr.eriniumgroup.skyzer.space.system.SpaceLandings;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Téléportation avec délai, annulation, cooldown par commande et mémoire de /back. Fil serveur seulement. */
public final class TeleportService {

    /** {@code target} est lu à l'arrivée : la cible d'un /tpa a pu bouger. Rend null si elle n'est plus là. */
    private record Pending(Supplier<TeleportTarget> target, String cooldownKey, long dueTick, Vec3 start, boolean cancelOnMove,
                           Predicate<ServerPlayer> beforeArrival) {}

    private static final Set<String> FREE_KEYS = Set.of("warp", "home", "back", "spawn");
    private static final Map<UUID, Pending> PENDING = new HashMap<>();
    private static final Map<UUID, Map<String, Long>> LAST_USE = new HashMap<>();

    private TeleportService() {}

    public static boolean isPending(UUID id) {
        return PENDING.containsKey(id);
    }

    public static boolean start(ServerPlayer p, TeleportTarget target, String cooldownKey, boolean cancelOnMove) {
        return start(p, target, cooldownKey, cancelOnMove, x -> true);
    }

    /** {@code beforeArrival} peut refuser à l'arrivée (paiement d'un warp) : la téléportation est alors annulée. */
    public static boolean start(ServerPlayer p, TeleportTarget target, String cooldownKey, boolean cancelOnMove, Predicate<ServerPlayer> beforeArrival) {
        return start(p, () -> target, cooldownKey, cancelOnMove, beforeArrival);
    }

    /** Ce joueur peut-il partir maintenant ? Sinon, il est prévenu : déjà en route, en combat, ou délai pas écoulé. */
    public static boolean ready(ServerPlayer p, String cooldownKey) {
        if (!Guard.realPlayer(p)) {
            return false;
        }
        long now = p.server.getTickCount();
        if (PENDING.containsKey(p.getUUID())) {
            p.sendSystemMessage(Texts.tr("essentials.teleport.already_pending"));
            return false;
        }
        if (CombatTag.holds(p)) {
            p.sendSystemMessage(Texts.tr("essentials.combat.no_teleport", CombatTag.secondsLeft(p)));
            return false;
        }
        boolean bypassCd = Perms.get(p, EssentialsPermissions.BYPASS_COOLDOWN);
        if (!bypassCd) {
            long remaining = remainingCooldown(p, cooldownKey, now);
            if (remaining > 0) {
                p.sendSystemMessage(Texts.tr("essentials.teleport.cooldown", Math.max(1, (remaining + 19) / 20)));
                return false;
            }
        }
        return true;
    }

    public static boolean start(ServerPlayer p, Supplier<TeleportTarget> target, String cooldownKey, boolean cancelOnMove, Predicate<ServerPlayer> beforeArrival) {
        if (!ready(p, cooldownKey)) {
            return false;
        }
        TeleportTarget first = target.get();
        if (first != null && !reachable(p, first, cooldownKey)) {
            return false;
        }
        long now = p.server.getTickCount();
        int warmup = Perms.get(p, EssentialsPermissions.BYPASS_WARMUP) ? 0
                : TeleportRules.warmupSeconds(Perms.get(p, EssentialsPermissions.TELEPORT_WARMUP), EssentialsConfig.WARMUP_SECONDS.get());
        if (warmup <= 0) {
            return arrive(p, new Pending(target, cooldownKey, now, p.position(), cancelOnMove, beforeArrival));
        }
        PENDING.put(p.getUUID(), new Pending(target, cooldownKey, now + warmup * 20L, p.position(), cancelOnMove, beforeArrival));
        return true;
    }

    /**
     * Une planète se gagne en fusée : ces commandes n'y mènent qu'un joueur qui s'y est déjà posé. Les warps du staff,
     * ses propres résidences et le retour à son dernier lieu restent libres.
     */
    private static boolean reachable(ServerPlayer p, TeleportTarget target, String key) {
        if (FREE_KEYS.contains(key) || target.dim() == p.level().dimension()
                || SpaceLandings.get(p.server).mayJump(p.getUUID(), target.dim())) {
            return true;
        }
        p.sendSystemMessage(Texts.tr("essentials.teleport.needs_rocket"));
        return false;
    }

    /** Note l'usage d'une commande sans se téléporter (une demande envoyée). */
    public static void used(ServerPlayer p, String cooldownKey) {
        LAST_USE.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).put(cooldownKey, (long) p.server.getTickCount());
    }

    private static long remainingCooldown(ServerPlayer p, String key, long now) {
        Long last = LAST_USE.getOrDefault(p.getUUID(), Map.of()).get(key);
        if (last == null) {
            return 0;
        }
        int cfg = TeleportRules.parseCooldowns(EssentialsConfig.COOLDOWNS.get()).getOrDefault(key, 0);
        int perm = EssentialsPermissions.COOLDOWN_COMMANDS.contains(key) ? Perms.get(p, EssentialsPermissions.cooldown(key)) : -1;
        return TeleportRules.remainingCooldownTicks(last, now, TeleportRules.cooldownSeconds(perm, cfg));
    }

    public static void cancel(ServerPlayer p, Component reason) {
        if (PENDING.remove(p.getUUID()) != null && reason != null) {
            p.sendSystemMessage(reason);
        }
    }

    /** Annulation sans joueur (déconnexion, mort) : rien à dire. */
    public static void forget(UUID id) {
        PENDING.remove(id);
    }

    public static void tick(MinecraftServer server) {
        if (PENDING.isEmpty()) {
            return;
        }
        long now = server.getTickCount();
        double tol = EssentialsConfig.MOVE_TOLERANCE.get();
        for (var it = new java.util.ArrayList<>(PENDING.entrySet()).iterator(); it.hasNext(); ) {
            var e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null || !p.isAlive()) {
                PENDING.remove(e.getKey());
                continue;
            }
            Pending pd = e.getValue();
            if (pd.cancelOnMove() && TeleportRules.movedTooFar(pd.start(), p.position(), tol)) {
                cancel(p, Texts.tr("essentials.teleport.cancelled_move"));
                continue;
            }
            if (CombatTag.holds(p)) {
                cancel(p, Texts.tr("essentials.combat.no_teleport", CombatTag.secondsLeft(p)));
                continue;
            }
            if (now >= pd.dueTick()) {
                PENDING.remove(e.getKey());
                arrive(p, pd);
            } else if ((pd.dueTick() - now) % 20 == 0) {
                p.sendSystemMessage(Texts.tr("essentials.teleport.countdown", (pd.dueTick() - now) / 20), true);
            }
        }
    }

    private static boolean arrive(ServerPlayer p, Pending pd) {
        TeleportTarget target = pd.target().get();
        if (target == null) {
            p.sendSystemMessage(Texts.tr("essentials.teleport.target_gone"));
            return false;
        }
        // la cible d'un /tpa a pu changer de monde pendant le délai
        if (!reachable(p, target, pd.cooldownKey())) {
            return false;
        }
        ServerLevel level = p.server.getLevel(target.dim());
        if (level == null) {
            p.sendSystemMessage(Texts.tr("essentials.teleport.world_missing"));
            return false;
        }
        Optional<Vec3> landing = SafeLanding.find(level, target.pos(), p.isSpectator() || p.getAbilities().mayfly);
        if (landing.isEmpty()) {
            p.sendSystemMessage(Texts.tr("essentials.teleport.unsafe"));
            return false;
        }
        if (!pd.beforeArrival().test(p)) {
            return false;
        }
        PlayerRecords.get(p.server).setBack(p.getUUID(), GlobalPos.of(p.level().dimension(), p.blockPosition()), p.getYRot(), p.getXRot());
        Vec3 v = landing.get();
        p.teleportTo(level, v.x, v.y, v.z, target.yaw(), target.pitch());
        p.resetFallDistance();
        if (!v.equals(target.pos())) {
            p.displayClientMessage(Texts.tr("essentials.teleport.moved_aside"), true);
        }
        LAST_USE.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).put(pd.cooldownKey(), (long) p.server.getTickCount());
        return true;
    }

    /** Pour les tests : oublie délais et cooldowns. */
    public static void resetForTests() {
        PENDING.clear();
        LAST_USE.clear();
    }
}
