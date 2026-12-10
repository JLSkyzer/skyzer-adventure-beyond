package fr.eriniumgroup.skyzer.client.vigie;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.vigie.VigieContent;
import fr.eriniumgroup.skyzer.vigie.VigieSetup;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Écran de face de la Vigie (client seulement ; l'écran de configuration est une page web par défaut). */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class VigieClient {

    private VigieClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers e) {
        if (VigieSetup.available()) {
            e.registerBlockEntityRenderer(VigieContent.STOCK_WATCHER_BE.get(), VigieRenderer::new);
        }
    }
}
