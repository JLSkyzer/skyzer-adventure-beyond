package fr.eriniumgroup.skyzer.space.city.mob;

import fr.eriniumgroup.skyzer.space.city.CityContent;
import fr.eriniumgroup.skyzer.world.entity.SkyzerGeoEntity;
import fr.eriniumgroup.skyzer.world.entity.ai.TickThrottle;
import fr.eriniumgroup.skyzer.world.fauna.ThrottledMeleeGoal;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

/**
 * Brouteur cristallin : paisible, broute l'herbe cristallisée. Corrompu (appelé par la Gardienne des Jardins), il
 * attaque, ne lâche rien et n'est pas sauvegardé.
 */
public class CrystalGrazer extends SkyzerGeoEntity {

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");

    private final TickThrottle graze = new TickThrottle(200);
    private boolean corrupted;

    public CrystalGrazer(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return createAttributes().add(Attributes.MAX_HEALTH, 16).add(Attributes.ATTACK_DAMAGE, 4)
                .add(Attributes.MOVEMENT_SPEED, 0.22);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new PanicGoal(this, 1.4) {
            @Override
            public boolean canUse() {
                return !corrupted && super.canUse();
            }
        });
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.9));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    public void corrupt() {
        corrupted = true;
        goalSelector.addGoal(2, new ThrottledMeleeGoal(this, 1.2));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 20, false, false, null));
    }

    public boolean corrupted() {
        return corrupted;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!corrupted && level() instanceof ServerLevel level && graze.ready(level.getGameTime())
                && level.getBlockState(blockPosition()).is(CityContent.CRYSTAL_GRASS.get())) {
            triggerAnim("corps", "attack");
            heal(2);
        }
    }

    @Override
    public boolean shouldBeSaved() {
        return !corrupted && super.shouldBeSaved();
    }

    @Override
    protected boolean shouldDropLoot() {
        return !corrupted && super.shouldDropLoot();
    }

    @Override
    protected void registerAnimations(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<CrystalGrazer> c = new AnimationController<>(this, "corps", 5, state -> {
            state.setAndContinue(state.isMoving() ? WALK : IDLE);
            return PlayState.CONTINUE;
        });
        c.triggerableAnim("attack", RawAnimation.begin().thenPlay("attack"));
        controllers.add(c);
    }
}
