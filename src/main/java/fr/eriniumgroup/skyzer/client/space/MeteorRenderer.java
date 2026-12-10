package fr.eriniumgroup.skyzer.client.space;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.eriniumgroup.skyzer.space.SpaceContent;
import fr.eriniumgroup.skyzer.space.event.FusioniteMeteor;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** Météore provisoire : le bloc de météorite, qui tournoie. */
public final class MeteorRenderer extends EntityRenderer<FusioniteMeteor> {

    public MeteorRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(FusioniteMeteor meteor, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, 0.5, 0);
        float spin = (meteor.tickCount + partialTick) * 11;
        pose.mulPose(Axis.YP.rotationDegrees(spin));
        pose.mulPose(Axis.XP.rotationDegrees(spin * 0.7f));
        pose.translate(-0.5, -0.5, -0.5);
        net.minecraft.client.Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                SpaceContent.FUSIONITE_METEORITE.get().defaultBlockState(), pose, buffers, 0xF000F0, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(meteor, yaw, partialTick, pose, buffers, light);
    }

    @Override
    @SuppressWarnings("deprecation")
    public ResourceLocation getTextureLocation(FusioniteMeteor meteor) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
