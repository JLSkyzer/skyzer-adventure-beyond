package fr.eriniumgroup.skyzer.client.domain;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.domain.DomainRules;
import fr.eriniumgroup.skyzer.domain.net.DomainArea;
import fr.eriniumgroup.skyzer.domain.net.DomainNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import org.joml.Matrix4f;

import java.util.Set;
import java.util.function.LongPredicate;

/** Rideaux de lumière sur les frontières : par une touche, et toujours Balise en main (E7.1). */
public final class DomainBorders {

    /** Sans touche par défaut : le pack en a déjà beaucoup. {@code /domaine contour} fait la même chose. */
    public static final KeyMapping TOGGLE = new KeyMapping("key.skyzer_beyond.domain_borders", InputConstants.Type.KEYSYM,
            InputConstants.UNKNOWN.getValue(), "key.categories.skyzer_beyond");

    private static final int REACH_CHUNKS = 8;
    private static final float BELOW = 24, ABOVE = 10;
    private static final int OK = 0x7FD08A, REFUSED = 0xE0604A;

    private static boolean shown;
    private static DomainNetwork.S2CPreview preview = new DomainNetwork.S2CPreview(false, 0, 0, false);

    private DomainBorders() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(TOGGLE));
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener((TickEvent.ClientTickEvent e) -> {
            while (e.phase == TickEvent.Phase.END && TOGGLE.consumeClick()) {
                toggle();
            }
        });
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            ClientDomains.clear();
            preview = new DomainNetwork.S2CPreview(false, 0, 0, false);
        });
        bus.addListener(DomainBorders::render);
    }

    static void toggle() {
        shown = !shown;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.displayClientMessage(Texts.tr(shown ? "domain.borders.on" : "domain.borders.off"), true);
        }
    }

    static void preview(DomainNetwork.S2CPreview m) {
        preview = m;
    }

    private static void render(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || mc.level == null || mc.player == null || !shown && !preview.shown()) {
            return;
        }
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType type = RenderType.debugQuads();
        VertexConsumer vc = buffers.getBuffer(type);
        ChunkPos center = mc.player.chunkPosition();
        for (DomainArea a : ClientDomains.in(mc.level.dimension())) {
            curtain(vc, pose.last().pose(), a.chunks(), c -> ClientDomains.at(mc.level.dimension(), ChunkPos.getX(c), ChunkPos.getZ(c)) == a, a.color(), center, (float) cam.y);
        }
        if (preview.shown()) {
            Set<Long> core = DomainRules.core(preview.chunkX(), preview.chunkZ());
            curtain(vc, pose.last().pose(), core.stream().mapToLong(Long::longValue).toArray(), core::contains, preview.ok() ? OK : REFUSED, center, (float) cam.y);
        }
        buffers.endBatch(type);
        pose.popPose();
    }

    private static void curtain(VertexConsumer vc, Matrix4f m, long[] chunks, LongPredicate inside, int color, ChunkPos center, float eye) {
        for (long c : chunks) {
            int x = ChunkPos.getX(c), z = ChunkPos.getZ(c);
            if (Math.abs(x - center.x) > REACH_CHUNKS || Math.abs(z - center.z) > REACH_CHUNKS) {
                continue;
            }
            // en retrait d'un cheveu : deux Domaines voisins gardent chacun leur couleur
            float x0 = (x << 4) + 0.02F, x1 = (x << 4) + 15.98F, z0 = (z << 4) + 0.02F, z1 = (z << 4) + 15.98F;
            if (!inside.test(ChunkPos.asLong(x, z - 1))) {
                wall(vc, m, x0, z0, x1, z0, color, eye);
            }
            if (!inside.test(ChunkPos.asLong(x, z + 1))) {
                wall(vc, m, x0, z1, x1, z1, color, eye);
            }
            if (!inside.test(ChunkPos.asLong(x - 1, z))) {
                wall(vc, m, x0, z0, x0, z1, color, eye);
            }
            if (!inside.test(ChunkPos.asLong(x + 1, z))) {
                wall(vc, m, x1, z0, x1, z1, color, eye);
            }
        }
    }

    private static void wall(VertexConsumer vc, Matrix4f m, float x0, float z0, float x1, float z1, int color, float eye) {
        int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
        float bottom = eye - BELOW, top = eye + ABOVE;
        vc.vertex(m, x0, bottom, z0).color(r, g, b, 120).endVertex();
        vc.vertex(m, x1, bottom, z1).color(r, g, b, 120).endVertex();
        vc.vertex(m, x1, top, z1).color(r, g, b, 0).endVertex();
        vc.vertex(m, x0, top, z0).color(r, g, b, 0).endVertex();
    }
}
