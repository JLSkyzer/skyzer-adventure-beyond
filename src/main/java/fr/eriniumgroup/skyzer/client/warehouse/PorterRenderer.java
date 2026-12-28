package fr.eriniumgroup.skyzer.client.warehouse;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.client.web.CrestImages;
import fr.eriniumgroup.skyzer.warehouse.net.S2CPorters;
import fr.eriniumgroup.skyzer.warehouse.porter.Motion;
import fr.eriniumgroup.skyzer.warehouse.porter.Pose;
import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import fr.eriniumgroup.skyzer.warehouse.rail.LiftBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Dessine les robots en déroulant leur mouvement : aucune entité, aucune position envoyée en continu. Les objets passent
 * vraiment du bras au plateau, et du plateau au bras.
 */
final class PorterRenderer {

    private static final ResourceLocation TEXTURE = SkyzerBeyond.id("textures/entity/porter.png");
    /** Durée du passage d'un objet entre le bras et le plateau, en ticks. */
    private static final double HAND_OVER = 8;
    private static final ItemStack JAR = new ItemStack(Items.GLASS);

    private PorterRenderer() {}

    static void onRender(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || level == null || ClientPorters.tracks().isEmpty()) {
            return;
        }
        double now = ClientPorters.now(level, e.getPartialTick());
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType type = RenderType.entityCutoutNoCull(TEXTURE);
        for (S2CPorters.Track t : ClientPorters.tracks().values()) {
            Pose p = t.motion().at(now);
            if (!e.getFrustum().isVisible(new AABB(p.x() - 0.6, p.y(), p.z() - 0.6, p.x() + 0.6, p.y() + p.mast() + 1.2, p.z() + 0.6))) {
                continue;
            }
            int low = LevelRenderer.getLightColor(level, BlockPos.containing(p.x(), p.y() + 0.5, p.z()));
            int high = LevelRenderer.getLightColor(level, BlockPos.containing(p.x(), p.y() + p.mast() + 0.5, p.z()));
            boolean blink = (now + t.id().hashCode() % 97) % 97 < 3;
            VertexConsumer vc = buffers.getBuffer(type);
            platforms(level, p, pose, vc, cam, low);
            pose.pushPose();
            pose.translate(p.x() - cam.x, p.y() - cam.y, p.z() - cam.z);
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-p.yaw()));
            // l'avant est vers +Z : monter relève l'avant
            pose.mulPose(Axis.XP.rotationDegrees(-t.motion().climb(now)));
            PorterModel.base(pose, vc, low, t.livery() == null ? -1 : t.livery().crest().textColor());
            PorterModel.mast(pose, vc, high, p.mast());
            // la tête tourne autour du mât, un peu en avant du centre
            pose.translate(0, PorterModel.headY(p.mast()), 0);
            pose.mulPose(Axis.YP.rotationDegrees(p.yaw() - p.armYaw()));
            PorterModel.head(pose, vc, high, p.arm(), blink);
            pose.popPose();
            buffers.endBatch(type);
            if (t.livery() != null) {
                livery(mc, t.livery(), p, t.motion().climb(now), pose, buffers, low);
            }
            items(mc, level, t, p, now, pose, buffers, low, high);
            pose.popPose();
        }
        buffers.endBatch();
    }

    /** Blason sur les flancs, sigle à l'arrière. */
    private static void livery(Minecraft mc, S2CPorters.Livery l, Pose p, double climb, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-p.yaw()));
        pose.mulPose(Axis.XP.rotationDegrees((float) -climb));
        PorterModel.crest(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(CrestImages.texture(l.crest()))), light);
        int wide = Math.max(1, mc.font.width(l.tag()));
        float s = Math.min(.0115F, .32F / wide);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.translate(0, PorterModel.tagY() + 3.5F * s, .4635);
        pose.scale(s, -s, s);
        mc.font.drawInBatch(l.tag(), -wide / 2F + .5F, 0, 0xFF000000 | l.crest().textColor(), false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, light);
        pose.popPose();
    }

    /** Le plateau d'un monte-charge attend au niveau du robot dès que celui-ci approche, et monte avec lui. */
    private static void platforms(ClientLevel level, Pose p, PoseStack pose, VertexConsumer vc, Vec3 cam, int light) {
        Set<BlockPos> around = new HashSet<>(Set.of(BlockPos.containing(p.x(), p.y() + 0.01, p.z())));
        Direction.Plane.HORIZONTAL.forEach(d -> around.add(BlockPos.containing(p.x() + d.getStepX() * 0.9, p.y() + 0.01, p.z() + d.getStepZ() * 0.9)));
        for (BlockPos at : around) {
            if (!(level.getBlockState(at).getBlock() instanceof LiftBlock)) {
                continue;
            }
            pose.pushPose();
            pose.translate(at.getX() + 0.5 - cam.x, p.y() - cam.y, at.getZ() + 0.5 - cam.z);
            PorterModel.platform(pose, vc, light);
            pose.popPose();
        }
    }

    private static void items(Minecraft mc, ClientLevel level, S2CPorters.Track t, Pose p, double now, PoseStack pose, MultiBufferSource buffers,
                              int low, int high) {
        List<Motion.Frame> f = t.motion().frames();
        double at = now - t.motion().start();
        // objet tout juste pris : il suit le bras qui se replie, puis glisse sur le plateau
        double taken = -1;
        if (!t.taken().isEmpty() && f.size() > 1 && f.get(0).pose().arm() == 1 && f.get(1).pose().arm() == 0) {
            taken = Mth.clamp((at - f.get(1).tick()) / HAND_OVER, 0, 1);
        }
        // objet à poser : il quitte le plateau juste avant que le bras se tende
        double given = -1;
        if (!t.given().isEmpty() && f.size() > 1 && f.get(f.size() - 1).pose().arm() == 1) {
            given = Mth.clamp((at - f.get(f.size() - 2).tick()) / HAND_OVER + 1, 0, 1);
        }
        int slot = 0;
        for (ItemStack s : t.cargo()) {
            boolean moving = taken >= 0 && taken < 1 && ItemStack.isSameItemSameTags(s, t.taken())
                    || given > 0 && ItemStack.isSameItemSameTags(s, t.given()) && s.getCount() <= 1;
            if (!moving) {
                tray(mc, level, s, p, slot, pose, buffers, low);
            }
            slot++;
        }
        if (taken >= 0 && taken < 1) {
            between(mc, level, t.taken(), p, 1 - taken, pose, buffers, high);
        } else if (given > 0) {
            between(mc, level, t.given(), p, given, pose, buffers, high);
        }
    }

    private static void tray(Minecraft mc, ClientLevel level, ItemStack s, Pose p, int slot, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-p.yaw()));
        pose.translate((slot - 1) * 0.195, PorterModel.trayY() + 0.02, -0.28);
        draw(mc, level, s, 0.36F, pose, buffers, light);
        pose.popPose();
    }

    /** @param k 0 : sur le plateau ; 1 : collé à la ventouse */
    private static void between(Minecraft mc, ClientLevel level, ItemStack s, Pose p, double k, PoseStack pose, MultiBufferSource buffers, int light) {
        double e = k * k * (3 - 2 * k), reach = PorterModel.reach(p.arm()) + 0.07;
        double yaw = Math.toRadians(p.yaw()), arm = Math.toRadians(p.armYaw());
        // lacet 0 = sud (+Z), 90 = ouest (-X)
        double x0 = Math.sin(yaw) * 0.28, z0 = -Math.cos(yaw) * 0.28, y0 = PorterModel.trayY() + 0.02;
        double x1 = -Math.sin(arm) * reach, z1 = Math.cos(arm) * reach, y1 = PorterModel.headY(p.mast()) - 0.075;
        pose.pushPose();
        pose.translate(Mth.lerp(e, x0, x1), Mth.lerp(e, y0, y1) + Math.sin(Math.PI * k) * 0.18, Mth.lerp(e, z0, z1));
        pose.mulPose(Axis.YP.rotationDegrees(-p.armYaw()));
        draw(mc, level, s, 0.42F, pose, buffers, light);
        pose.popPose();
    }

    private static void draw(Minecraft mc, ClientLevel level, ItemStack s, float scale, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.scale(scale, scale, scale);
        if (s.getItem() instanceof DropItem) {
            // un fluide voyage dans un petit bocal : la plaque du modèle, épaissie en cube, derrière du verre
            pose.pushPose();
            pose.scale(0.62F, 0.62F, 0.62F * 8);
            show(mc, level, s, pose, buffers, light);
            pose.popPose();
            pose.scale(1.4F, 1.4F, 1.4F);
            show(mc, level, JAR, pose, buffers, light);
            return;
        }
        show(mc, level, s, pose, buffers, light);
    }

    private static void show(Minecraft mc, ClientLevel level, ItemStack s, PoseStack pose, MultiBufferSource buffers, int light) {
        mc.getItemRenderer().renderStatic(s, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, level, 0);
    }
}
