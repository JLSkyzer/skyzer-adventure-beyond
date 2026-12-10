package fr.eriniumgroup.skyzer.world.guardian;

import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;

import java.util.List;

/** Vélarbre, Gardien de la Sève (Acte I) : mêlée, racines annoncées, puis pollen empoisonné. */
public class SeveGuardian extends GuardianEntity {

    private final AbilityClock roots = new AbilityClock(160);
    private final AbilityClock pollen = new AbilityClock(240);

    public SeveGuardian(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    public SkyzerOrder order() {
        return SkyzerOrder.SEVE;
    }

    @Override
    public float[] phaseThresholds() {
        return new float[]{0.5f};
    }

    @Override
    protected GuardianConfig.Stats stats() {
        return GuardianConfig.SEVE;
    }

    @Override
    protected void abilities(ServerLevel level, LivingEntity target, long now) {
        melee(target);
        if (roots.tryUse(now, 1)) {
            triggerAnim("corps", "ability_1");
            strike(target.position(), 20, 3, 4, true, ParticleTypes.HAPPY_VILLAGER);
        }
        if (phase() >= 1 && pollen.tryUse(now, 1)) {
            List<ServerPlayer> players = opponents(level);
            if (!players.isEmpty()) {
                triggerAnim("corps", "ability_2");
                ServerPlayer p = players.get(random.nextInt(players.size()));
                AreaEffectCloud cloud = new AreaEffectCloud(level, p.getX(), p.getY(), p.getZ());
                cloud.setOwner(this);
                cloud.setRadius(4);
                cloud.setDuration(120);
                cloud.setWaitTime(10);
                cloud.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
                level.addFreshEntity(cloud);
            }
        }
    }
}
