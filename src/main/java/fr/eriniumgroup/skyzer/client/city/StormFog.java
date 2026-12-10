package fr.eriniumgroup.skyzer.client.city;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Brume et flocons de la tempête de givre, dans la Cité seulement, avec un budget de particules fixe. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT)
public final class StormFog {

    private static final int PARTICLES_PER_TICK = 40;

    private static boolean running;
    private static int distance = 24;

    private StormFog() {}

    static void set(boolean active, int fog) {
        running = active;
        if (active) {
            distance = Mth.clamp(fog, 8, 128);
        }
    }

    private static boolean visible() {
        LocalPlayer p = Minecraft.getInstance().player;
        return running && p != null && p.level().dimension() == SkyzerDimensions.FROZEN_CITY;
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.RenderFog e) {
        if (visible() && e.getFarPlaneDistance() > distance) {
            e.setNearPlaneDistance(distance * 0.15f);
            e.setFarPlaneDistance(distance);
            e.setCanceled(true); // Forge n'applique ces distances que si l'événement est annulé
        }
    }

    @SubscribeEvent
    public static void snow(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.isPaused() || mc.level == null || !visible()) {
            return;
        }
        RandomSource r = mc.level.random;
        for (int i = 0; i < PARTICLES_PER_TICK; i++) {
            mc.level.addParticle(ParticleTypes.SNOWFLAKE,
                    mc.player.getX() + (r.nextDouble() - 0.5) * 24,
                    mc.player.getY() + r.nextDouble() * 12 - 2,
                    mc.player.getZ() + (r.nextDouble() - 0.5) * 24,
                    0.25, -0.06, 0.05);
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        running = false;
    }
}
