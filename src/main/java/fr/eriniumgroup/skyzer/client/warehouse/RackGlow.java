package fr.eriniumgroup.skyzer.client.warehouse;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import fr.eriniumgroup.skyzer.warehouse.WarehouseSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import java.util.List;

/** « Où est-ce ? » : les blocs montrés battent doucement en orange, visibles à travers les murs, puis s'éteignent. */
final class RackGlow {

    private static final long MILLIS = 12_000;
    private static List<AABB> boxes = List.of();
    private static long until;

    private RackGlow() {}

    static void show(List<BlockPos> blocks) {
        boxes = blocks.stream().map(b -> new AABB(b).inflate(0.02)).toList();
        until = System.currentTimeMillis() + MILLIS;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(WarehouseSounds.LOCATE.get(), 1F, 1F));
    }

    static void clear() {
        boxes = List.of();
    }

    static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || boxes.isEmpty()) {
            return;
        }
        long left = until - System.currentTimeMillis();
        if (left <= 0) {
            clear();
            return;
        }
        float a = (float) (0.65 + 0.35 * Math.sin(left / 220.0)) * Math.min(1F, left / 1500F);
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        buf.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (AABB b : boxes) {
            LevelRenderer.addChainedFilledBoxVertices(pose, buf, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, 1F, 0.48F, 0.27F, 0.28F * a);
        }
        Tesselator.getInstance().end();
        RenderSystem.setShader(GameRenderer::getRendertypeLinesShader);
        RenderSystem.lineWidth(3F);
        buf.begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR_NORMAL);
        for (AABB b : boxes) {
            LevelRenderer.renderLineBox(pose, buf, b, 1F, 0.79F, 0.66F, a);
        }
        Tesselator.getInstance().end();
        RenderSystem.lineWidth(1F);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        pose.popPose();
    }
}
