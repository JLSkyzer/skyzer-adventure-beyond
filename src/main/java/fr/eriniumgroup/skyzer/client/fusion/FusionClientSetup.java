package fr.eriniumgroup.skyzer.client.fusion;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.fusion.FusionContent;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Écran du noyau et rendu du port cinétique. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class FusionClientSetup {

    private FusionClientSetup() {}

    @SubscribeEvent
    public static void screens(FMLClientSetupEvent e) {
        e.enqueueWork(() -> MenuScreens.register(FusionContent.MENU.get(), FusionScreen::new));
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(FusionContent.KINETIC_PORT_ENTITY.get(), KineticPortRenderer::new);
    }
}
