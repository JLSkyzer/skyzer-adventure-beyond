package fr.eriniumgroup.skyzer.client.spawn;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.eriniumgroup.skyzer.spawn.block.PresentoirKitsBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Icônes des kits qui tournent au-dessus du présentoir. */
public final class PresentoirKitsRenderer implements BlockEntityRenderer<PresentoirKitsBlockEntity> {

    public PresentoirKitsRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(PresentoirKitsBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        List<ItemStack> icons = be.icons();
        if (icons.isEmpty() || be.getLevel() == null) {
            return;
        }
        float t = (be.getLevel().getGameTime() + partial) * 2f;
        for (int i = 0; i < icons.size(); i++) {
            pose.pushPose();
            double a = Math.toRadians(i * 360.0 / icons.size() + t);
            pose.translate(0.5 + Math.cos(a) * 0.28, 1.15 + Math.sin(t / 15.0 + i) * 0.04, 0.5 + Math.sin(a) * 0.28);
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(t * 2));
            pose.scale(0.45f, 0.45f, 0.45f);
            Minecraft.getInstance().getItemRenderer().renderStatic(icons.get(i), ItemDisplayContext.FIXED, light, overlay, pose, buffers, be.getLevel(), 0);
            pose.popPose();
        }
    }
}
