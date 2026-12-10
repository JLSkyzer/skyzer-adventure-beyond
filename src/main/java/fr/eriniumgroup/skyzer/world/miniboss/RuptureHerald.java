package fr.eriniumgroup.skyzer.world.miniboss;

import fr.eriniumgroup.skyzer.relic.RelicType;
import fr.eriniumgroup.skyzer.world.entity.ai.TickThrottle;
import fr.eriniumgroup.skyzer.world.fauna.DirectFlightGoal;
import fr.eriniumgroup.skyzer.world.fauna.FaunaContent;
import fr.eriniumgroup.skyzer.world.fauna.RuptureWraith;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.ForgeEventFactory;

/** Héraut de la Rupture : vole, tire des traits ; à mi-vie, appelle une fois deux Spectres. */
public class RuptureHerald extends MiniBossEntity {

    private final TickThrottle bolt = new TickThrottle(50);
    private boolean called;

    public RuptureHerald(EntityType<? extends RuptureHerald> type, Level level) {
        super(type, level);
        moveControl = new FlyingMoveControl(this, 20, true);
        setNoGravity(true);
    }

    @Override
    public MiniBossKind kind() {
        return MiniBossKind.RUPTURE_HERALD;
    }

    @Override
    protected BossEvent.BossBarColor barColor() {
        return BossEvent.BossBarColor.PURPLE;
    }

    @Override
    protected RelicType relic() {
        return RelicType.HERALD_PLUME;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(2, new DirectFlightGoal(this, 1.0, 40, 8));
    }

    @Override
    protected boolean ranged() {
        return true;
    }

    @Override
    protected String movingAnimation() {
        return "fly";
    }

    @Override
    protected void abilities(ServerLevel level, LivingEntity target, long now, boolean enraged) {
        getLookControl().setLookAt(target, 30f, 30f);
        if (hasLineOfSight(target) && bolt.ready(now)) {
            shoot(level, target, (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
        }
        if (enraged && !called) {
            called = true;
            act("ability");
            playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 1.5F, 0.7F);
            summon(level, -2);
            summon(level, 2);
        }
    }

    private void summon(ServerLevel level, int dx) {
        BlockPos at = blockPosition().offset(dx, 1, 0);
        RuptureWraith wraith = FaunaContent.RUPTURE_WRAITH.get().create(level);
        if (wraith == null) {
            return;
        }
        wraith.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, getYRot(), 0);
        ForgeEventFactory.onFinalizeSpawn(wraith, level, level.getCurrentDifficultyAt(at), MobSpawnType.MOB_SUMMONED,
                null, null);
        if (!wraith.isSpawnCancelled()) {
            level.addFreshEntity(wraith);
        }
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Called", called);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        called = tag.getBoolean("Called");
    }
}
