package fr.eriniumgroup.skyzer.space.city.mob;

import fr.eriniumgroup.skyzer.world.sentinel.SentinelBase;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Sentinelle d'élite : hostile à tous, bouclier de givre contre les projectiles. Sauvage, elle disparaît au loin
 * (jamais d'accumulation) ; liée à un défi de l'Atelier, elle n'attaque que son joueur, n'est blessée que par lui et
 * n'est pas sauvegardée.
 */
public class EliteSentinel extends SentinelBase {

    @Nullable
    private UUID challenger;

    public EliteSentinel(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return createAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.ATTACK_DAMAGE, 9)
                .add(Attributes.ARMOR, 8).add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.FOLLOW_RANGE, 32);
    }

    public void setChallenger(UUID player) {
        this.challenger = player;
    }

    @Nullable
    public UUID challenger() {
        return challenger;
    }

    @Override
    protected boolean hostileTo(ServerPlayer p) {
        return challenger == null || p.getUUID().equals(challenger);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (challenger != null && source.getEntity() != null && !challenger.equals(source.getEntity().getUUID())
                && !(source.getEntity() instanceof OwnableEntity pet && challenger.equals(pet.getOwnerUUID()))) {
            return false;
        }
        return super.hurt(source, source.is(DamageTypeTags.IS_PROJECTILE) ? amount * 0.5f : amount);
    }

    // la base se déclare persistante : seule une Sentinelle de défi le reste
    @Override
    public boolean isPersistenceRequired() {
        return challenger != null;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return challenger == null;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return challenger == null;
    }

    @Override
    public boolean shouldBeSaved() {
        return challenger == null && super.shouldBeSaved();
    }
}
