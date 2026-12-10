package fr.eriniumgroup.skyzer.world.fauna;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

/** Rôdeur cristallin : poursuit sa proie et bondit sur elle. */
public class CrystalProwler extends RuptureCreature {

    private ThrottledMeleeGoal melee;
    private int leapCooldown = 80;

    public CrystalProwler(EntityType<? extends CrystalProwler> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return createAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.ATTACK_DAMAGE, 5)
                .add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.FOLLOW_RANGE, 20);
    }

    public static boolean canSpawn(EntityType<CrystalProwler> type, ServerLevelAccessor level, MobSpawnType reason,
                                   BlockPos pos, RandomSource random) {
        return monsterRules(type, level, reason, pos, random);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(0, new FloatGoal(this));
        melee = new ThrottledMeleeGoal(this, 1.0);
        goalSelector.addGoal(2, melee);
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
    }

    /** Recherches de chemin lancées par la poursuite (essais). */
    public int paths() {
        return melee.paths();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (leapCooldown > 0) {
            leapCooldown--;
            return;
        }
        LivingEntity target = getTarget();
        if (target == null || !onGround()) {
            return;
        }
        double d = distanceToSqr(target);
        if (d < 9 || d > 64 || !getSensing().hasLineOfSight(target)) {
            return;
        }
        leapCooldown = 80;
        Vec3 to = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ()).normalize().scale(0.7);
        setDeltaMovement(to.x, 0.45, to.z);
        hasImpulse = true;
        triggerAnim(FaunaAnimations.ACTION, "attack");
    }
}
