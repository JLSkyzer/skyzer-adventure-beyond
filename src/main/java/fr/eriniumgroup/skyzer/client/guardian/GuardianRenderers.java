package fr.eriniumgroup.skyzer.client.guardian;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.world.guardian.GuardianContent;
import fr.eriniumgroup.skyzer.world.guardian.GuardianEntity;
import fr.eriniumgroup.skyzer.world.guardian.StarBolt;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Rendu des Gardiens et de leur trait ({@code geo/entity/guardian_*.geo.json}, les zones lumineuses viennent des {@code _glowmask}). */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class GuardianRenderers {

    private GuardianRenderers() {}

    private static final class Guardian<T extends GuardianEntity> extends GeoEntityRenderer<T> {
        private Guardian(EntityRendererProvider.Context context, String name) {
            super(context, new DefaultedEntityGeoModel<>(SkyzerBeyond.id(name), true));
            shadowRadius = 0.9f;
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }
    }

    private static final class Bolt extends GeoEntityRenderer<StarBolt> {
        private Bolt(EntityRendererProvider.Context context) {
            super(context, new DefaultedEntityGeoModel<>(SkyzerBeyond.id("star_bolt")));
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(GuardianContent.SEVE.get(), c -> new Guardian<>(c, "guardian_seve"));
        e.registerEntityRenderer(GuardianContent.ENGRENAGE.get(), c -> new Guardian<>(c, "guardian_engrenage"));
        e.registerEntityRenderer(GuardianContent.ETOILES.get(), c -> new Guardian<>(c, "guardian_etoiles"));
        e.registerEntityRenderer(GuardianContent.STAR_BOLT.get(), Bolt::new);
    }
}
