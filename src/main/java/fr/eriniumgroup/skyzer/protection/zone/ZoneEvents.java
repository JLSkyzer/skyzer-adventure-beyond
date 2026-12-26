package fr.eriniumgroup.skyzer.protection.zone;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.EnumSet;
import java.util.Set;

/** Règles des zones protégées côté événements Forge (contrat §3.14) : combat, explosions, monstres, projectiles. Le terrain passe par {@code protection.guard}. */
public final class ZoneEvents {

    /** Types d'apparition refusés pour un hostile dans une zone {@code NO_HOSTILE_SPAWN}. */
    private static final Set<MobSpawnType> BLOCKED_SPAWNS = EnumSet.of(MobSpawnType.NATURAL, MobSpawnType.CHUNK_GENERATION, MobSpawnType.SPAWNER,
            MobSpawnType.STRUCTURE, MobSpawnType.PATROL, MobSpawnType.REINFORCEMENT, MobSpawnType.EVENT, MobSpawnType.JOCKEY,
            MobSpawnType.MOB_SUMMONED, MobSpawnType.TRIGGERED, MobSpawnType.CONVERSION);

    private ZoneEvents() {}

    private static boolean in(LevelAccessor level, BlockPos pos, ZoneFlag flag) {
        return ZoneService.hasFlag(level, pos, flag);
    }

    /** Joueur réel avec la permission de contournement (jamais pour {@code NO_ETAL}) ; un faux joueur n'a jamais le contournement. */
    static boolean bypass(Entity e, ZoneFlag flag) {
        return e instanceof Player p && Guard.realPlayer(p) && p instanceof ServerPlayer sp
                && ZoneRules.bypass(Perms.has(sp, "skyzer_beyond.spawn.bypass", sp.hasPermissions(2)), flag);
    }

    private static void deny(Entity e, String key) {
        if (e instanceof ServerPlayer sp && Guard.realPlayer(sp)) {
            sp.displayClientMessage(Texts.tr("zone.denied." + key), true);
        }
    }

    // ---------------------------------------------------------------- NO_PVP

    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent e) {
        if (e.getEntity() instanceof Player victim && e.getSource().getEntity() instanceof Player attacker
                && (in(victim.level(), victim.blockPosition(), ZoneFlag.NO_PVP) || in(attacker.level(), attacker.blockPosition(), ZoneFlag.NO_PVP))
                && !bypass(attacker, ZoneFlag.NO_PVP)) {
            e.setCanceled(true);
            deny(attacker, "pvp");
        }
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent e) {
        if (e.getTarget() instanceof Player victim
                && (in(victim.level(), victim.blockPosition(), ZoneFlag.NO_PVP) || in(e.getEntity().level(), e.getEntity().blockPosition(), ZoneFlag.NO_PVP))
                && !bypass(e.getEntity(), ZoneFlag.NO_PVP)) {
            e.setCanceled(true);
            deny(e.getEntity(), "pvp");
        }
    }

    // ---------------------------------------------------------------- NO_EXPLOSION

    @SubscribeEvent
    public static void onExplosionStart(ExplosionEvent.Start e) {
        if (in(e.getLevel(), BlockPos.containing(e.getExplosion().getPosition()), ZoneFlag.NO_EXPLOSION)) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onExplosionDetonate(ExplosionEvent.Detonate e) {
        e.getAffectedBlocks().removeIf(p -> in(e.getLevel(), p, ZoneFlag.NO_EXPLOSION));
        e.getAffectedEntities().removeIf(en -> in(e.getLevel(), en.blockPosition(), ZoneFlag.NO_EXPLOSION));
    }

    // ---------------------------------------------------------------- hostiles

    @SubscribeEvent
    public static void onSpawnCheck(MobSpawnEvent.PositionCheck e) {
        if (e.getEntity() instanceof Enemy && BLOCKED_SPAWNS.contains(e.getSpawnType())
                && in(e.getLevel(), BlockPos.containing(e.getX(), e.getY(), e.getZ()), ZoneFlag.NO_HOSTILE_SPAWN)) {
            e.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void onFinalizeSpawn(MobSpawnEvent.FinalizeSpawn e) {
        if (e.getEntity() instanceof Enemy && BLOCKED_SPAWNS.contains(e.getSpawnType())
                && in(e.getLevel(), BlockPos.containing(e.getX(), e.getY(), e.getZ()), ZoneFlag.NO_HOSTILE_SPAWN)) {
            e.setSpawnCancelled(true);
        }
    }

    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent e) {
        LivingEntity target = e.getNewTarget();
        if (e.getEntity() instanceof Enemy && target instanceof Player p && in(p.level(), p.blockPosition(), ZoneFlag.NO_HOSTILE_TARGET)) {
            e.setNewTarget(null);
        }
    }

    // ---------------------------------------------------------------- projectiles

    @SubscribeEvent
    public static void onProjectileImpact(ProjectileImpactEvent e) {
        BlockPos at = BlockPos.containing(e.getRayTraceResult().getLocation());
        var proj = e.getProjectile();
        if (!in(proj.level(), at, ZoneFlag.STOP_PROJECTILES)) {
            return;
        }
        Entity owner = proj.getOwner();
        if (owner == null || !in(owner.level(), owner.blockPosition(), ZoneFlag.STOP_PROJECTILES)) {
            e.setCanceled(true);
            proj.discard();
        }
    }
}
