package fr.eriniumgroup.skyzer.space.equipment;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.space.Space;
import fr.eriniumgroup.skyzer.space.SpaceConfig;
import fr.eriniumgroup.skyzer.web.RateLimiter;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Parachute, propulseur, vol plané et sauts propulsés : le client envoie une intention, le serveur décide. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class MobilityServer {

    public static final byte THRUST_ON = 1;
    public static final byte THRUST_OFF = 2;
    public static final byte BOOST = 3;
    public static final byte GLIDE_ON = 4;
    public static final byte GLIDE_OFF = 5;

    public static final int FLAG_PARACHUTE = 1;
    public static final int FLAG_THRUST = 2;
    public static final int FLAG_GLIDE = 4;

    private static final RateLimiter RATE = new RateLimiter(20, System::currentTimeMillis);

    private MobilityServer() {}

    public static void handle(ServerPlayer p, byte action) {
        if (Guard.realPlayer(p) && RATE.tryAcquire(p.getUUID())) {
            apply(p, action);
        }
    }

    /** Sans le contrôle de connexion ni de débit (essais). */
    public static void apply(ServerPlayer p, byte action) {
        if (!Space.active(p.level()) || p.isSpectator() || !p.isAlive()) {
            return;
        }
        SpaceEquipment eq = SpaceEquipment.of(p).orElse(null);
        if (eq == null) {
            return;
        }
        switch (action) {
            case THRUST_ON -> {
                ItemStack module = eq.module(ModuleKind.PROPULSOR);
                eq.thrusting = !module.isEmpty() && !p.isPassenger()
                        && MobilityRules.canThrust(PropulsorModuleItem.energy(module), SpaceConfig.PROPULSOR_PER_TICK.get());
            }
            case THRUST_OFF -> eq.thrusting = false;
            case BOOST -> boost(p, eq);
            case GLIDE_ON -> eq.gliding = fusionAllowed(p, eq) && !p.onGround() && !p.isPassenger();
            case GLIDE_OFF -> eq.gliding = false;
            default -> {
            }
        }
    }

    private static boolean fusionAllowed(ServerPlayer p, SpaceEquipment eq) {
        return SpaceConfig.FUSION_MOBILITY.get() && eq.fullSuit(Space.FUSION_SUIT)
                && !MobilityRules.combatLocked(p.level().getGameTime(), eq.lastPvp,
                SpaceConfig.FUSION_LOCK_TICKS.get(), SpaceConfig.FUSION_IN_PVP.get());
    }

    private static void boost(ServerPlayer p, SpaceEquipment eq) {
        long now = p.level().getGameTime();
        if (p.onGround() || p.isPassenger() || !fusionAllowed(p, eq)
                || !MobilityRules.canBoost(now, eq.lastBoost, SpaceConfig.BOOST_COOLDOWN.get(), eq.boostsInAir,
                SpaceConfig.BOOSTS_PER_AIRTIME.get(), false)) {
            return;
        }
        eq.lastBoost = now;
        eq.boostsInAir++;
        Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
        double h = SpaceConfig.BOOST_HORIZONTAL.get();
        p.setDeltaMovement(look.x * h, SpaceConfig.BOOST_VERTICAL.get(), look.z * h);
        p.hurtMarked = true;
        p.fallDistance = 0;
    }

    public static void stop(SpaceEquipment eq) {
        eq.parachuteOpen = false;
        eq.thrusting = false;
        eq.gliding = false;
    }

    public static void tick(ServerPlayer p, SpaceEquipment eq) {
        boolean grounded = p.onGround() || p.isInWater() || p.isInLava() || p.isPassenger() || p.getAbilities().flying;
        if (grounded) {
            eq.boostsInAir = 0;
            eq.gliding = false;
        }
        if (eq.thrusting) {
            ItemStack module = eq.module(ModuleKind.PROPULSOR);
            int cost = SpaceConfig.PROPULSOR_PER_TICK.get();
            if (module.isEmpty() || p.isPassenger()
                    || !MobilityRules.canThrust(PropulsorModuleItem.energy(module), cost)) {
                eq.thrusting = false;
            } else if (!p.onGround()) {
                PropulsorModuleItem.setEnergy(module, PropulsorModuleItem.energy(module) - cost);
                p.fallDistance = 0;
                if (p.tickCount % 20 == 0) {
                    eq.markChanged();
                }
            }
        }
        if (eq.gliding && !fusionAllowed(p, eq)) {
            eq.gliding = false;
        }
        if (eq.parachuteOpen) {
            eq.parachuteOpen = !grounded && !eq.gliding && !eq.thrusting && eq.hasModule(ModuleKind.PARACHUTE);
        } else if (!grounded && !eq.gliding && !eq.thrusting) {
            eq.parachuteOpen = MobilityRules.parachuteDeploys(eq.hasModule(ModuleKind.PARACHUTE), p.onGround(),
                    p.fallDistance, p.getDeltaMovement().y, SpaceConfig.PARACHUTE_DEPLOY_FALL.get());
        }
        if (eq.parachuteOpen || eq.gliding) {
            p.fallDistance = 0;
        }
        // le serveur dédié expulse un joueur « en vol » sans permission : ces mouvements sont voulus
        if (eq.parachuteOpen || eq.gliding || eq.thrusting) {
            fr.eriniumgroup.skyzer.space.SpaceSetup.allowFloating(p);
        }
    }

    public static int flags(SpaceEquipment eq) {
        return (eq.parachuteOpen ? FLAG_PARACHUTE : 0) | (eq.thrusting ? FLAG_THRUST : 0) | (eq.gliding ? FLAG_GLIDE : 0);
    }

    @SubscribeEvent
    public static void fall(LivingFallEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && Space.active(p.level())
                && SpaceEquipment.of(p).map(eq -> eq.parachuteOpen || eq.gliding).orElse(false)) {
            e.setDistance(0);
            e.setDamageMultiplier(0);
        }
    }

    /** Un dégât entre joueurs verrouille la mobilité de la combinaison de Fusion des deux côtés. */
    @SubscribeEvent
    public static void combat(LivingHurtEvent e) {
        if (e.getEntity() instanceof Player victim && e.getSource().getEntity() instanceof Player attacker
                && victim != attacker && !victim.level().isClientSide) {
            long now = victim.level().getGameTime();
            SpaceEquipment.of(victim).ifPresent(eq -> eq.lastPvp = now);
            SpaceEquipment.of(attacker).ifPresent(eq -> eq.lastPvp = now);
        }
    }
}
