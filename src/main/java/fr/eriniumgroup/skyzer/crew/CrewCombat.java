package fr.eriniumgroup.skyzer.crew;

import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Tirs entre membres (E3.5), coupés par défaut : mêlée, projectiles, balles, potions néfastes, animaux et montures
 * apprivoisés. Le PvP avec tous les autres joueurs ne change pas.
 */
public final class CrewCombat {

    private CrewCombat() {}

    /** Joueur derrière une entité : lui-même, le tireur d'un projectile, le maître d'un animal. */
    @Nullable
    public static UUID ownerOf(@Nullable Entity e) {
        if (e instanceof Player p) {
            return p.getUUID();
        }
        if (e instanceof OwnableEntity pet) {
            return pet.getOwnerUUID();
        }
        if (e instanceof TraceableEntity shot && shot.getOwner() != e) {
            return ownerOf(shot.getOwner());
        }
        return e instanceof AreaEffectCloud cloud ? ownerOf(cloud.getOwner()) : null;
    }

    private static boolean shielded(@Nullable Entity attacker, Entity victim) {
        UUID a = ownerOf(attacker);
        UUID v = a == null ? null : ownerOf(victim);
        return v != null && CrewIndex.shielded(a, v);
    }

    public static void onAttack(LivingAttackEvent e) {
        if (shielded(e.getSource().getEntity(), e.getEntity()) || shielded(e.getSource().getDirectEntity(), e.getEntity())) {
            e.setCanceled(true);
        }
    }

    public static void onMelee(AttackEntityEvent e) {
        if (shielded(e.getEntity(), e.getTarget())) {
            e.setCanceled(true);
        }
    }

    /** Vrai si cet effet néfaste vient d'un membre protégé (appelé par le mixin de {@code LivingEntity.addEffect}). */
    public static boolean blocksEffect(LivingEntity victim, MobEffectInstance effect, @Nullable Entity source) {
        return source != null && !victim.level().isClientSide && effect.getEffect().getCategory() == MobEffectCategory.HARMFUL
                && shielded(source, victim);
    }
}
