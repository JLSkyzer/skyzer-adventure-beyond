package fr.eriniumgroup.skyzer.client.messenger;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.messenger.flight.FlightMath;
import fr.eriniumgroup.skyzer.messenger.flight.Leg;
import fr.eriniumgroup.skyzer.messenger.flight.Waypoint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;

/**
 * Dessine les Messagers en vol à partir des trajectoires reçues : aucune entité (décision 1 du plan M4). Le modèle
 * est orienté vers sa destination, suit un arc vertical cosmétique et ses rotors tournent avec le temps.
 */
public final class MessengerRenderer {

    private static final ResourceLocation TEXTURE = SkyzerBeyond.id("textures/entity/messenger.png");
    private static final ResourceLocation GLOW = SkyzerBeyond.id("textures/entity/messenger_glowmask.png");

    /** Le modèle fait un bloc et demi d'envergure : doublé, on le lit à vingt blocs. */
    private static final float SCALE = 2F;

    private static MessengerModel model;

    private MessengerRenderer() {}

    private static MessengerModel model(Minecraft mc) {
        if (model == null) {
            model = new MessengerModel(mc.getEntityModels().bakeLayer(MessengerModel.LAYER));
        }
        return model;
    }

    /** Les modèles baked sont rechargés avec les ressources. */
    public static void invalidate() {
        model = null;
    }

    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || ClientFlights.isEmpty()) {
            return;
        }
        float pt = e.getPartialTick();
        double now = ClientFlights.now(level, pt);
        String dim = level.dimension().location().toString();
        Vec3 cam = e.getCamera().getPosition();
        MessengerModel m = model(mc);
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        float spin = level.getGameTime() + pt;
        // la coque, puis les parties lumineuses en pleine lumière par-dessus
        for (RenderType type : new RenderType[] {RenderType.entityCutoutNoCull(TEXTURE), RenderType.eyes(GLOW)}) {
            draw(level, m, pose, buffers.getBuffer(type), cam, dim, now, spin);
            buffers.endBatch(type);
        }
    }

    private static void draw(ClientLevel level, MessengerModel m, PoseStack pose, VertexConsumer vc, Vec3 cam, String dim,
                             double now, float spin) {
        for (Leg leg : ClientFlights.legs().values()) {
            if (now < leg.startTick() || now > leg.endTick()) {
                continue;
            }
            Waypoint w = FlightMath.position(leg, now);
            if (!w.dim().equals(dim)) {
                continue;
            }
            double p = FlightMath.progress(leg, now);
            double y = w.y() + ClientFlights.ARC * Math.sin(Math.PI * p);
            Waypoint ahead = FlightMath.position(leg, now + 2);
            float yaw = 0F;
            if (ahead.dim().equals(dim)) {
                double dx = ahead.x() - w.x();
                double dz = ahead.z() - w.z();
                if (dx * dx + dz * dz > 1.0e-6) {
                    yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                }
            }
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(w.x(), y, w.z()));
            pose.pushPose();
            pose.translate(w.x() - cam.x, y - cam.y, w.z() - cam.z);
            pose.mulPose(Axis.YP.rotationDegrees(180F - yaw));
            pose.scale(-SCALE, -SCALE, SCALE);
            pose.translate(0F, -1.501F, 0F);
            m.setupAnim(spin + (float) (leg.startTick() % 360));
            m.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }
}
