package fr.eriniumgroup.skyzer.client.city;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.city.CityContent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Rendu des créatures de la Cité ({@code geo/entity/<nom>.geo.json}, lueurs dans les {@code _glowmask}). */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class CityRenderers {

    private CityRenderers() {}

    private static final class Glowing<T extends LivingEntity & GeoEntity> extends GeoEntityRenderer<T> {
        private Glowing(net.minecraft.client.renderer.entity.EntityRendererProvider.Context context, String name,
                        boolean headTurn, float shadow) {
            super(context, new DefaultedEntityGeoModel<>(SkyzerBeyond.id(name), headTurn));
            shadowRadius = shadow;
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers e) {
        geo(e, CityContent.ELITE_SENTINEL.get(), "elite_sentinel", true, 0.8f);
        geo(e, CityContent.ECHO.get(), "echo", true, 0.3f);
        geo(e, CityContent.VOID_RAY.get(), "void_ray", false, 0.7f);
        geo(e, CityContent.CRYSTAL_GRAZER.get(), "crystal_grazer", true, 0.6f);
        geo(e, CityContent.FROST_WARDEN.get(), "frost_warden", true, 1.0f);
        geo(e, CityContent.ECHO_OF_RUPTURE.get(), "echo_of_rupture", true, 1.2f);
    }

    private static <T extends LivingEntity & GeoEntity> void geo(EntityRenderersEvent.RegisterRenderers e,
                                                                EntityType<T> type, String name, boolean headTurn,
                                                                float shadow) {
        e.registerEntityRenderer(type, c -> new Glowing<>(c, name, headTurn, shadow));
    }
}
