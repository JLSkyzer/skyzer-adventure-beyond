package fr.eriniumgroup.skyzer.essentials.combat;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class CombatEvents {

    private CombatEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurt(LivingHurtEvent e) {
        CombatTag.onHurt(e);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            CombatTag.clear(p.getUUID());
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END) {
            CombatTag.tick(e.getServer());
            CombatLinger.tick(e.getServer());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onStopping(ServerStoppingEvent e) {
        CombatLinger.releaseAll();
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent e) {
        CombatTag.reset();
        fr.eriniumgroup.skyzer.essentials.rtp.RtpService.reset();
    }
}
