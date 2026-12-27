package fr.eriniumgroup.skyzer.client.warehouse;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import java.util.Collection;

/** Boîtes de lumière dans le monde : un voile et des arêtes. */
final class GlowBoxes {

    /** @param color 0xRRGGBB */
    record Style(int color, float veil, float edge, float width, boolean throughWalls) {}

    /** Pas {@code AFTER_LEVEL} : la matrice donnée à cette étape est la projection, tout se dessine hors de l'écran. */
    static final RenderLevelStageEvent.Stage STAGE = RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS;

    private GlowBoxes() {}

    static void draw(RenderLevelStageEvent e, Collection<AABB> boxes, Style s) {
        if (boxes.isEmpty()) {
            return;
        }
        float r = (s.color >> 16 & 255) / 255F, g = (s.color >> 8 & 255) / 255F, b = (s.color & 255) / 255F;
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (s.throughWalls) {
            RenderSystem.disableDepthTest();
        }
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        buf.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (AABB a : boxes) {
            LevelRenderer.addChainedFilledBoxVertices(pose, buf, a.minX, a.minY, a.minZ, a.maxX, a.maxY, a.maxZ, r, g, b, s.veil);
        }
        Tesselator.getInstance().end();
        RenderSystem.setShader(GameRenderer::getRendertypeLinesShader);
        RenderSystem.lineWidth(s.width);
        buf.begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR_NORMAL);
        for (AABB a : boxes) {
            LevelRenderer.renderLineBox(pose, buf, a, r + (1 - r) * .4F, g + (1 - g) * .4F, b + (1 - b) * .4F, s.edge);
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
