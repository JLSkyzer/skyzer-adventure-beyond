package fr.eriniumgroup.skyzer.relic;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingBreatheEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerXpEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Effets des reliques. Tout relit le réglage à chaque fois : une relique désactivée cesse d'agir sans être
 * déséquipée, attributs compris (retirés dans la seconde).
 */
public final class RelicEffects {

    private static final int CALM_TICKS = 160;
    private static final Map<UUID, Long> LAST_DAMAGE = new ConcurrentHashMap<>();

    private record Bonus(RelicType type, String value, Attribute attribute, AttributeModifier.Operation operation) {
        UUID id() {
            return UUID.nameUUIDFromBytes(("skyzer_beyond:relic:" + type.id() + ":" + value).getBytes(StandardCharsets.UTF_8));
        }
    }

    private RelicEffects() {}

    private static Bonus[] bonuses() {
        return new Bonus[]{
                new Bonus(RelicType.ECHO_CROWN, "health", Attributes.MAX_HEALTH, AttributeModifier.Operation.ADDITION),
                new Bonus(RelicType.ROGUE_CORE, "resistance", Attributes.KNOCKBACK_RESISTANCE, AttributeModifier.Operation.ADDITION),
                new Bonus(RelicType.HERALD_PLUME, "bonus", Attributes.MOVEMENT_SPEED, AttributeModifier.Operation.MULTIPLY_TOTAL),
                new Bonus(RelicType.FUSION_RING, "armor", Attributes.ARMOR, AttributeModifier.Operation.ADDITION),
                new Bonus(RelicType.FUSION_RING, "toughness", Attributes.ARMOR_TOUGHNESS, AttributeModifier.Operation.ADDITION)};
    }

    /** Aucun dégât reçu depuis 160 ticks. */
    public static boolean untouched(LivingEntity entity) {
        Long last = LAST_DAMAGE.get(entity.getUUID());
        return last == null || entity.level().getGameTime() - last >= CALM_TICKS;
    }

    /**
     * Pose ou retire les modificateurs d'attribut selon les reliques portées. Permanents pour que la vie en plus
     * survive à une reconnexion ; ce balayage les retire dès que la relique n'agit plus.
     */
    public static void refresh(ServerPlayer p) {
        for (Bonus b : bonuses()) {
            AttributeInstance instance = p.getAttribute(b.attribute());
            if (instance == null) {
                continue;
            }
            UUID id = b.id();
            AttributeModifier present = instance.getModifier(id);
            double wanted = RelicItem.active(p, b.type()) ? RelicConfig.value(b.type(), b.value()) : 0;
            if (present != null && present.getAmount() == wanted) {
                continue;
            }
            if (present != null) {
                instance.removeModifier(id);
            }
            if (wanted != 0) {
                instance.addPermanentModifier(new AttributeModifier(id, "skyzer_beyond:" + b.type().id(), wanted, b.operation()));
            }
        }
        if (p.getHealth() > p.getMaxHealth()) {
            p.setHealth(p.getMaxHealth());
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.player instanceof ServerPlayer p && p.tickCount % 20 == 0) {
            refresh(p);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        LAST_DAMAGE.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void damaged(LivingDamageEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getAmount() > 0) {
            LAST_DAMAGE.put(p.getUUID(), p.level().getGameTime());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void thorns(LivingHurtEvent e) {
        DamageSource source = e.getSource();
        if (!(e.getEntity() instanceof ServerPlayer p) || !(source.getEntity() instanceof LivingEntity attacker)
                || attacker == p || source.getDirectEntity() != attacker || source.is(DamageTypes.THORNS)
                || !RelicItem.active(p, RelicType.BRAMBLE_THORN)) {
            return;
        }
        float back = RelicMath.thornsReturn(e.getAmount(), RelicConfig.value(RelicType.BRAMBLE_THORN, "share"),
                RelicConfig.value(RelicType.BRAMBLE_THORN, "max"));
        if (back > 0) {
            attacker.hurt(p.damageSources().thorns(p), back);
        }
    }

    @SubscribeEvent
    public static void breakSpeed(PlayerEvent.BreakSpeed e) {
        Player p = e.getEntity();
        if (RelicItem.active(p, RelicType.GEAR_BRACER)) {
            e.setNewSpeed((float) (e.getNewSpeed() * (1 + RelicConfig.value(RelicType.GEAR_BRACER, "bonus"))));
        }
    }

    @SubscribeEvent
    public static void fall(LivingFallEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && RelicItem.active(p, RelicType.BROKEN_ASTROLABE)) {
            e.setDamageMultiplier((float) (e.getDamageMultiplier() * RelicConfig.value(RelicType.BROKEN_ASTROLABE, "factor")));
        }
    }

    @SubscribeEvent
    public static void wither(MobEffectEvent.Applicable e) {
        if (e.getEffectInstance().getEffect() == MobEffects.WITHER && e.getEntity() instanceof ServerPlayer p
                && RelicItem.active(p, RelicType.ECHO_CROWN)) {
            e.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void breathe(LivingBreatheEvent e) {
        if (e.getEntity() instanceof Player p && !e.canBreathe() && RelicItem.active(p, RelicType.BREATH_PEARL)) {
            e.setConsumeAirAmount(RelicMath.breathConsumed(e.getConsumeAirAmount(),
                    RelicConfig.value(RelicType.BREATH_PEARL, "factor"), p.level().getGameTime()));
        }
    }

    @SubscribeEvent
    public static void experience(PlayerXpEvent.PickupXp e) {
        if (e.getEntity() instanceof ServerPlayer p && RelicItem.active(p, RelicType.WANDERER_RING)) {
            int bonus = RelicMath.bonusXp(e.getOrb().getValue(), RelicConfig.value(RelicType.WANDERER_RING, "bonus"),
                    p.getRandom().nextDouble());
            if (bonus > 0) {
                p.giveExperiencePoints(bonus);
            }
        }
    }
}
