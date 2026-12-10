package fr.eriniumgroup.skyzer.client.world;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.world.sentinel.SentinelBase;
import fr.eriniumgroup.skyzer.world.sentinel.SentinelEntities;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Rendu des Sentinelles ({@code geo/entity/sentinel_*.geo.json}, les zones lumineuses viennent des {@code _glowmask}). */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class SentinelRenderers {

    private SentinelRenderers() {}

    private static final class Renderer<T extends SentinelBase> extends GeoEntityRenderer<T> {
        private Renderer(EntityRendererProvider.Context context, String name, boolean turnsHead) {
            super(context, new DefaultedEntityGeoModel<>(SkyzerBeyond.id(name), turnsHead));
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(SentinelEntities.WARDEN.get(), c -> new Renderer<>(c, "sentinel_warden", true));
        e.registerEntityRenderer(SentinelEntities.SAPCASTER.get(), c -> new Renderer<>(c, "sentinel_sapcaster", true));
        e.registerEntityRenderer(SentinelEntities.DRONE.get(), c -> new Renderer<>(c, "sentinel_drone", false));
        e.registerEntityRenderer(SentinelEntities.COLOSSUS.get(), c -> new Renderer<>(c, "sentinel_colossus", true));
    }
}
