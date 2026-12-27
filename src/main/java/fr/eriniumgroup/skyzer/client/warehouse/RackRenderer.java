package fr.eriniumgroup.skyzer.client.warehouse;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlock;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackStorage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/** Façade d'un rack : l'objet posé dans sa case, et sa quantité dessous. */
final class RackRenderer implements BlockEntityRenderer<RackBlockEntity> {

    private static final double TEXT_DISTANCE = 12;

    @Override
    public int getViewDistance() {
        return 40;
    }

    @Override
    public void render(RackBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight, int overlay) {
        RackStorage<ItemKey> s = be.storage();
        if (be.getLevel() == null || s.isEmpty() || !(be.getBlockState().getBlock() instanceof WarehouseBlock)) {
            return;
        }
        Direction front = be.getBlockState().getValue(WarehouseBlock.FACING);
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 toCam = cam.subtract(Vec3.atCenterOf(be.getBlockPos()));
        // vue de dos ou de profil : rien à dessiner
        if (toCam.x * front.getStepX() + toCam.z * front.getStepZ() < 0.45) {
            return;
        }
        boolean text = toCam.lengthSqr() < TEXT_DISTANCE * TEXT_DISTANCE;
        int light = LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().relative(front));
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        // repère de la façade : +X à droite pour qui regarde, +Z vers lui
        pose.mulPose(Axis.YP.rotationDegrees(-front.toYRot()));
        for (int i = 0; i < RackStorage.SLOTS; i++) {
            ItemKey k = s.key(i);
            if (k == null) {
                continue;
            }
            pose.pushPose();
            pose.translate(i % 2 == 0 ? -0.225 : 0.225, i < 2 ? 0.225 : -0.225, 0);
            pose.pushPose();
            pose.translate(0, 0.045, 0.405);
            pose.scale(0.5F, 0.5F, 0.32F);
            // FIXED montre l'objet de dos : on le retourne vers le joueur
            pose.mulPose(Axis.YP.rotationDegrees(180));
            Minecraft.getInstance().getItemRenderer().renderStatic(k.stack(1), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers,
                    be.getLevel(), 0);
            pose.popPose();
            if (text) {
                Font font = Minecraft.getInstance().font;
                String n = shortCount(s.count(i));
                pose.translate(0, -0.108, 0.47);
                float z = Math.min(0.0125F, 0.36F / Math.max(1, font.width(n)));
                pose.scale(z, -z, z);
                font.drawInBatch(n, -font.width(n) / 2F, 0, 0xFFFFE3B0, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0,
                        LightTexture.FULL_BRIGHT);
            }
            pose.popPose();
        }
        pose.popPose();
    }

    /** 999, 1,2 k, 34 k, 1,5 M : trois chiffres au plus. */
    static String shortCount(long n) {
        if (n < 1000) {
            return Long.toString(n);
        }
        String unit = n < 1_000_000 ? "k" : "M";
        long tenth = n / (n < 1_000_000 ? 100 : 100_000);
        return (tenth < 100 && tenth % 10 != 0 ? tenth / 10 + "." + tenth % 10 : Long.toString(tenth / 10)) + unit;
    }
}
