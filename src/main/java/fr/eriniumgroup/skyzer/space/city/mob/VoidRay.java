package fr.eriniumgroup.skyzer.space.city.mob;

import fr.eriniumgroup.skyzer.world.entity.SkyzerGeoEntity;
import fr.eriniumgroup.skyzer.world.entity.ai.TickThrottle;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

import javax.annotation.Nullable;

/**
 * Raie du vide : plane au-dessus du vide, plonge sur un joueur proche d'un bord et le repousse. Vol sans recherche de
 * chemin ; sauvage et jamais sauvegardée.
 */
public class VoidRay extends SkyzerGeoEntity implements Enemy {

    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("fly");
    private static final double SPEED = 0.28;

    private final TickThrottle targeting = new TickThrottle(20);
    @Nullable
    private Vec3 post;
    @Nullable
    private ServerPlayer prey;
    private int rest;

    public VoidRay(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return createAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.ATTACK_DAMAGE, 5)
                .add(Attributes.FOLLOW_RANGE, 32);
    }

    /** Vrai à moins de 6 blocs d'un bord d'île (une colonne voisine tombe dans le vide). Chunks chargés seulement. */
    public static boolean nearEdge(ServerLevel level, BlockPos pos) {
        for (int dx = -6; dx <= 6; dx += 3) {
            for (int dz = -6; dz <= 6; dz += 3) {
                int x = pos.getX() + dx;
                int z = pos.getZ() + dz;
                if (level.hasChunk(x >> 4, z >> 4) && voidColumn(level, x, z)) {
                    return true;
                }
            }
        }
        return false;
    }

    static boolean voidColumn(ServerLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) <= level.getMinBuildHeight();
    }

    @Override
    protected void registerGoals() {
        // vol piloté par customServerAiStep
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (post == null) {
            post = position();
        }
        if (rest > 0) {
            rest--;
        }
        if (targeting.ready(level.getGameTime())) {
            prey = null;
            for (ServerPlayer p : level.players()) {
                if (!p.isCreative() && !p.isSpectator() && p.isAlive() && distanceToSqr(p) < 32 * 32
                        && nearEdge(level, p.blockPosition())) {
                    prey = p;
                    break;
                }
            }
        }
        boolean diving = prey != null && prey.isAlive() && prey.level() == level && rest == 0;
        Vec3 goal;
        if (diving) {
            goal = prey.position().add(0, 0.8, 0);
            if (getBoundingBox().inflate(0.4).intersects(prey.getBoundingBox())) {
                if (doHurtTarget(prey)) {
                    prey.knockback(1.2, getX() - prey.getX(), getZ() - prey.getZ());
                    prey.hurtMarked = true;
                }
                triggerAnim("corps", "attack");
                rest = 80;
            }
        } else {
            double a = (level.getGameTime() + getId() * 37) / 60.0;
            goal = post.add(Math.cos(a) * 9, Math.sin(a * 0.7) * 2, Math.sin(a) * 9);
        }
        Vec3 to = goal.subtract(position());
        Vec3 v = to.lengthSqr() < 0.04 ? Vec3.ZERO : to.normalize().scale(diving ? SPEED * 2 : SPEED);
        setDeltaMovement(getDeltaMovement().scale(0.6).add(v.scale(0.4)));
        if (v.lengthSqr() > 1e-4) {
            float yaw = (float) (Math.atan2(v.z, v.x) * 180 / Math.PI) - 90;
            setYRot(yaw);
            yBodyRot = yaw;
            yHeadRot = yaw;
        }
    }

    @Override
    public void travel(Vec3 input) {
        move(MoverType.SELF, getDeltaMovement());
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void push(Entity other) {
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return true;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return true;
    }

    @Override
    protected void registerAnimations(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<VoidRay> c = new AnimationController<>(this, "corps", 5, state -> {
            state.setAndContinue(FLY);
            return PlayState.CONTINUE;
        });
        c.triggerableAnim("attack", RawAnimation.begin().thenPlay("dive"));
        controllers.add(c);
    }
}
