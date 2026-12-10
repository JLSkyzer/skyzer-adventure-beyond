package fr.eriniumgroup.skyzer.world.fauna;

import fr.eriniumgroup.skyzer.world.entity.SkyzerGeoEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import software.bernie.geckolib.core.animation.AnimatableManager;

/**
 * Créature hostile née de la Rupture. {@code Enemy} : refusée par les zones sans hostiles, retirée en Paisible, comme
 * un monstre vanilla.
 */
public abstract class RuptureCreature extends SkyzerGeoEntity implements Enemy {

    protected RuptureCreature(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        xpReward = 5;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return true;
    }

    @Override
    public SoundSource getSoundSource() {
        return SoundSource.HOSTILE;
    }

    /** Règles d'un monstre vanilla (nos créatures n'héritent pas de {@code Monster}). */
    static boolean monsterRules(EntityType<? extends Mob> type, ServerLevelAccessor level, MobSpawnType reason,
                                BlockPos pos, RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL && Monster.isDarkEnoughToSpawn(level, pos, random)
                && Mob.checkMobSpawnRules(type, level, reason, pos, random);
    }

    @Override
    protected void registerAnimations(AnimatableManager.ControllerRegistrar controllers) {
        FaunaAnimations.register(controllers, this, posture(), "attack");
    }

    protected java.util.function.Function<Boolean, String> posture() {
        return FaunaAnimations.walking();
    }
}
