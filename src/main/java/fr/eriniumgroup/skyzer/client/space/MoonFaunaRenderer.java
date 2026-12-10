package fr.eriniumgroup.skyzer.client.space;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Faune lunaire : modèle GeckoLib et couche lumineuse. */
final class MoonFaunaRenderer<T extends LivingEntity & GeoEntity> extends GeoEntityRenderer<T> {

    private final boolean translucent;

    /** {@code translucent} : les voiles du rasecratère laissent voir au travers. */
    MoonFaunaRenderer(EntityRendererProvider.Context context, String name, float shadow, boolean translucent) {
        super(context, new DefaultedEntityGeoModel<T>(SkyzerBeyond.id(name)));
        this.shadowRadius = shadow;
        this.translucent = translucent;
        addRenderLayer(new AutoGlowingGeoLayer<>(this) {
            @Override
            public void render(PoseStack pose, T animatable, BakedGeoModel model, RenderType type,
                               MultiBufferSource buffers, VertexConsumer buffer, float partialTick, int light, int overlay) {
                // un rôdeur lointain n'est que volutes : ses yeux ne le trahissent pas
                if (!animatable.isInvisible()) {
                    super.render(pose, animatable, model, type, buffers, buffer, partialTick, light, overlay);
                }
            }
        });
    }

    @Override
    public RenderType getRenderType(T animatable, ResourceLocation texture, MultiBufferSource buffers, float partialTick) {
        return translucent ? RenderType.entityTranslucent(texture)
                : super.getRenderType(animatable, texture, buffers, partialTick);
    }
}
