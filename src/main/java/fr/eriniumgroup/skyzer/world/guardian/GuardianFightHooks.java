package fr.eriniumgroup.skyzer.world.guardian;

import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Mise à l'échelle des dégâts reçus et infligés par tout boss qui a un combat actif. */
public final class GuardianFightHooks {

    private GuardianFightHooks() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void hurt(LivingHurtEvent e) {
        GuardianFight dealt = GuardianFight.of(e.getSource().getEntity());
        if (dealt != null) {
            e.setAmount(dealt.adjustOutgoingDamage(e.getAmount()));
        }
        GuardianFight taken = GuardianFight.of(e.getEntity());
        if (taken != null) {
            e.setAmount(taken.adjustIncomingDamage(e.getAmount()));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void damaged(LivingDamageEvent e) {
        GuardianFight taken = GuardianFight.of(e.getEntity());
        if (taken != null) {
            taken.recordDealtDamage(e.getSource(), e.getAmount());
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) {
        GuardianFight.clearAll();
    }
}
