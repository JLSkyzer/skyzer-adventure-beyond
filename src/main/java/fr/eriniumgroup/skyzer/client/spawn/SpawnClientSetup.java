package fr.eriniumgroup.skyzer.client.spawn;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.spawn.entity.SpawnEntities;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Rendus des entités du spawn (client seulement). */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class SpawnClientSetup {

    private SpawnClientSetup() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(SpawnEntities.SENTINELLE.get(), SpawnSentinelRenderer::new);
        e.registerBlockEntityRenderer(fr.eriniumgroup.skyzer.spawn.SpawnBlocks.PANTHEON_BE.get(), PantheonRenderer::new);
        e.registerBlockEntityRenderer(fr.eriniumgroup.skyzer.spawn.SpawnBlocks.PRESENTOIR_BE.get(), PresentoirKitsRenderer::new);
        e.registerEntityRenderer(fr.eriniumgroup.skyzer.spawn.entity.SpawnEntities.AUBERGISTE.get(), AubergisteRenderer::new);
    }
}
