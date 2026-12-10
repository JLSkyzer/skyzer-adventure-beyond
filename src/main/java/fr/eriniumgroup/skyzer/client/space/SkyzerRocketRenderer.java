package fr.eriniumgroup.skyzer.client.space;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import earth.terrarium.adastra.common.entities.vehicles.Rocket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Fusée de rang 5 : même pose que celle d'Ad Astra (tremblement au décollage, inclinaison), notre modèle. */
public final class SkyzerRocketRenderer extends EntityRenderer<Rocket> {

    private static final float PIVOT = 1.55f;

    public SkyzerRocketRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.5f;
    }

    @Override
    public void render(Rocket rocket, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(rocket, yaw, partialTick, pose, buffers, light);
        if (!Minecraft.getInstance().isPaused() && (rocket.isLaunching() || rocket.hasLaunched())) {
            yaw += (float) (rocket.level().random.nextGaussian() * 0.3);
        }
        pose.pushPose();
        pose.translate(0, PIVOT, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.mulPose(Axis.ZP.rotationDegrees(-Mth.lerp(partialTick, rocket.xRotO, rocket.getXRot())));
        pose.translate(0, -PIVOT, 0);
        GeoMesh.ROCKET.draw(pose, buffers, RenderType.entityCutoutNoCull(GeoMesh.ROCKET.texture()), light, b -> true);
        GeoMesh.ROCKET.glow(pose, buffers, b -> true);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(Rocket rocket) {
        return GeoMesh.ROCKET.texture();
    }
}
