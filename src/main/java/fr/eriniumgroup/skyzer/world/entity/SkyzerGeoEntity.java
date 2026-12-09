package fr.eriniumgroup.skyzer.world.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Base des entités animées par GeckoLib (Sentinelles, Aubergiste, faune, Gardiens). Règle d'IA : aucun but ne lance de recherche de
 * chemin à chaque tick ; les sous-classes recalculent un chemin au plus toutes les 20 ticks, avec {@code TickThrottle}.
 */
public abstract class SkyzerGeoEntity extends PathfinderMob implements GeoEntity {

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    protected SkyzerGeoEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    /** Vie 20, vitesse 0,25, attaque 2, portée de suivi 16. */
    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    protected abstract void registerAnimations(AnimatableManager.ControllerRegistrar controllers);

    @Override
    public final void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        registerAnimations(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
