package fr.eriniumgroup.skyzer.client.world;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.world.fauna.FaunaContent;
import fr.eriniumgroup.skyzer.world.fauna.SapGrazer;
import fr.eriniumgroup.skyzer.world.miniboss.MiniBossContent;
import fr.eriniumgroup.skyzer.world.mount.SkyGlider;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

import java.util.function.Predicate;

/**
 * Rendu de la faune, du Planeur, du Glaneur et des mini-boss : modèles convertis des planches validées
 * ({@code art/planches/m14/convertir.py}), parties lumineuses en couche émissive.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class FaunaRenderers {

    private FaunaRenderers() {}

    /** Modèle dont certains os se cachent selon l'état de l'entité (toison, harnais). */
    private static final class Model<T extends LivingEntity & GeoEntity> extends DefaultedEntityGeoModel<T> {

        private final String[] bones;
        private final Predicate<T> hidden;

        private Model(String name, Predicate<T> hidden, String... bones) {
            super(SkyzerBeyond.id(name), false);
            this.hidden = hidden;
            this.bones = bones;
        }

        @Override
        public void setCustomAnimations(T animatable, long instanceId, AnimationState<T> state) {
            super.setCustomAnimations(animatable, instanceId, state);
            for (String name : bones) {
                boolean hide = hidden.test(animatable);
                getBone(name).ifPresent(bone -> bone.setHidden(hide));
            }
        }
    }

    private static final class Renderer<T extends LivingEntity & GeoEntity> extends GeoEntityRenderer<T> {

        private final boolean translucent;

        private Renderer(EntityRendererProvider.Context context, DefaultedEntityGeoModel<T> model, float shadow,
                         boolean translucent) {
            super(context, model);
            this.shadowRadius = shadow;
            this.translucent = translucent;
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }

        @Override
        public RenderType getRenderType(T animatable, ResourceLocation texture, MultiBufferSource buffers, float partial) {
            return translucent ? RenderType.entityTranslucent(texture)
                    : super.getRenderType(animatable, texture, buffers, partial);
        }

        @Override
        public void preRender(PoseStack pose, T animatable, BakedGeoModel model, MultiBufferSource buffers,
                              VertexConsumer buffer, boolean isReRender, float partialTick, int light, int overlay,
                              float red, float green, float blue, float alpha) {
            // les petits : le même modèle en réduction
            if (!isReRender && animatable.isBaby()) {
                pose.scale(0.5f, 0.5f, 0.5f);
            }
            super.preRender(pose, animatable, model, buffers, buffer, isReRender, partialTick, light, overlay, red,
                    green, blue, alpha);
        }
    }

    private static <T extends LivingEntity & GeoEntity> void register(EntityRenderersEvent.RegisterRenderers e,
                                                                      EntityType<T> type, String name, float shadow,
                                                                      boolean translucent) {
        e.registerEntityRenderer(type, c -> new Renderer<>(c, new DefaultedEntityGeoModel<T>(SkyzerBeyond.id(name), false),
                shadow, translucent));
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(FaunaContent.SAP_GRAZER.get(), c -> new Renderer<>(c,
                new Model<SapGrazer>("sap_grazer", SapGrazer::isSheared, "toison", "toison_tete"), 0.6f, false));
        e.registerEntityRenderer(FaunaContent.SKY_GLIDER.get(), c -> new Renderer<>(c,
                new Model<SkyGlider>("sky_glider", g -> !g.isSaddled(), "harnais", "harnais_cou"), 1.2f, true));
        register(e, FaunaContent.BRASS_BEETLE.get(), "brass_beetle", 0.35f, false);
        register(e, FaunaContent.STAR_MOTH.get(), "star_moth", 0.2f, false);
        register(e, FaunaContent.RUPTURE_WRAITH.get(), "rupture_wraith", 0.4f, false);
        register(e, FaunaContent.CRYSTAL_PROWLER.get(), "crystal_prowler", 0.7f, true);
        register(e, FaunaContent.COG_MITE.get(), "cog_mite", 0.25f, false);
        register(e, FaunaContent.GLEANER.get(), "gleaner", 0.25f, false);
        register(e, MiniBossContent.BRAMBLE.get(), "rupture_bramble", 1.1f, false);
        register(e, MiniBossContent.AUTOMATON.get(), "rogue_automaton", 1.1f, false);
        register(e, MiniBossContent.HERALD.get(), "rupture_herald", 0.7f, true);
    }
}
