package fr.eriniumgroup.skyzer.client.space;

import earth.terrarium.adastra.api.client.events.AdAstraClientEvents;
import earth.terrarium.adastra.client.renderers.entities.vehicles.RocketRenderer;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.SpaceContent;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Écran, rendus et dessin du système Skyzer. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class SpaceClientSetup {

    private SpaceClientSetup() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent e) {
        e.enqueueWork(() -> {
            MenuScreens.register(SpaceContent.EQUIPMENT_MENU.get(), SpaceEquipmentScreen::new);
            AdAstraClientEvents.RenderSolarSystemEvent.register(SkyzerSystemRenderer::render);
        });
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(SkyzerRocketModel.LAYER, SkyzerRocketModel::createLayer);
        e.registerLayerDefinition(ParachuteLayer.LAYER, ParachuteLayer::createLayer);
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers e) {
        for (String skin : e.getSkins()) {
            LivingEntityRenderer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> renderer = e.getSkin(skin);
            if (renderer != null) {
                renderer.addLayer(new ParachuteLayer(renderer, e.getEntityModels().bakeLayer(ParachuteLayer.LAYER)));
            }
        }
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(SpaceContent.TIER_5_ROCKET.get(),
                c -> new RocketRenderer(c, SkyzerRocketModel.LAYER, SpaceItemExtensions.ROCKET_TEXTURE));
        e.registerEntityRenderer(SpaceContent.METEOR.get(), MeteorRenderer::new);
        geo(e, SpaceContent.REGOLITH_GRAZER.get(), "regolith_grazer", 0.5f);
        geo(e, SpaceContent.CRATER_SKIMMER.get(), "crater_skimmer", 0.35f);
        geo(e, SpaceContent.UMBRAL_STALKER.get(), "umbral_stalker", 0.4f);
    }

    private static <T extends LivingEntity & GeoEntity> void geo(EntityRenderersEvent.RegisterRenderers e,
                                                               EntityType<T> type, String name, float shadow) {
        e.registerEntityRenderer(type, c -> {
            GeoEntityRenderer<T> renderer = new GeoEntityRenderer<>(c, new DefaultedEntityGeoModel<T>(SkyzerBeyond.id(name))) {
            };
            return renderer.withScale(1f);
        });
    }
}
