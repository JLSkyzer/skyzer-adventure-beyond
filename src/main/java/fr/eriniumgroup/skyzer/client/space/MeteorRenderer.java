package fr.eriniumgroup.skyzer.client.space;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.eriniumgroup.skyzer.space.event.FusioniteMeteor;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Predicate;

/** Le météore : la roche tournoie, la traînée reste au-dessus d'elle. */
public final class MeteorRenderer extends EntityRenderer<FusioniteMeteor> {

    private static final Predicate<String> TRAIL = b -> b.startsWith("trail");

    public MeteorRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(FusioniteMeteor meteor, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float spin = (meteor.tickCount + partialTick) * 11;
        pose.pushPose();
        pose.translate(0, 0.5, 0);
        pose.mulPose(Axis.YP.rotationDegrees(spin));
        pose.mulPose(Axis.XP.rotationDegrees(spin * 0.7f));
        pose.translate(0, -0.5, 0);
        draw(pose, buffers, TRAIL.negate());
        pose.popPose();
        pose.pushPose();
        // la traînée du modèle monte à 45 degrés : on la redresse, la chute est verticale
        pose.translate(0, 0.5, 0);
        pose.mulPose(Axis.XP.rotationDegrees(-45));
        pose.translate(0, -0.5, 0);
        draw(pose, buffers, TRAIL);
        pose.popPose();
        super.render(meteor, yaw, partialTick, pose, buffers, light);
    }

    private static void draw(PoseStack pose, MultiBufferSource buffers, Predicate<String> bones) {
        GeoMesh.METEOR.draw(pose, buffers, RenderType.entityTranslucent(GeoMesh.METEOR.texture()),
                LightTexture.FULL_BRIGHT, bones);
        GeoMesh.METEOR.glow(pose, buffers, bones);
    }

    @Override
    public ResourceLocation getTextureLocation(FusioniteMeteor meteor) {
        return GeoMesh.METEOR.texture();
    }
}
