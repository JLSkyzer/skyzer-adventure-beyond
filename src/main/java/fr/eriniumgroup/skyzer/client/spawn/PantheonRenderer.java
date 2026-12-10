package fr.eriniumgroup.skyzer.client.spawn;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.eriniumgroup.skyzer.spawn.board.PantheonBlock;
import fr.eriniumgroup.skyzer.spawn.board.PantheonBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Map;

/** Texte du Panthéon : un classement par colonne, les 5 premiers (or {@code #fbbf24}), face au mur. */
public final class PantheonRenderer implements BlockEntityRenderer<PantheonBlockEntity> {

    private static final int GOLD = 0xFBBF24, WHITE = 0xE6EDF3;
    /** Écart entre colonnes et largeur utile d'une colonne, en pixels de texte (0,011 bloc chacun). */
    private static final int COLUMN = 124, TEXT = 112;
    private final Font font;

    public PantheonRenderer(BlockEntityRendererProvider.Context ctx) {
        this.font = ctx.getFont();
    }

    @Override
    public void render(PantheonBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof PantheonBlock) || be.boards().isEmpty()) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-state.getValue(PantheonBlock.FACING).toYRot()));
        pose.translate(0, 0, -0.5 + 0.26);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180));
        float scale = 0.011f;
        pose.scale(-scale, -scale, scale);
        int column = 0, columns = Math.min(3, be.boards().size());
        for (Map.Entry<String, List<PantheonBlockEntity.Line>> b : be.boards().entrySet()) {
            if (column >= columns) {
                break;
            }
            float centre = (column - (columns - 1) / 2f) * COLUMN;
            float half = TEXT / 2f;
            drawFitted(Component.translatable("skyzer_beyond.leaderboard." + b.getKey()), centre, -34, pose, buffers, light);
            int row = 0;
            for (PantheonBlockEntity.Line l : b.getValue()) {
                float y = -22 + row * 10;
                int value = font.width(l.valueText());
                String name = font.plainSubstrByWidth((row + 1) + ". " + l.name(), TEXT - value - 4);
                font.drawInBatch(name, centre - half, y, WHITE, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
                font.drawInBatch(l.valueText(), centre + half - value, y, GOLD, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
                row++;
            }
            column++;
        }
        pose.popPose();
    }

    /** Titre centré, réduit s'il est plus large que sa colonne. */
    private void drawFitted(Component text, float centre, float y, PoseStack pose, MultiBufferSource buffers, int light) {
        int width = font.width(text);
        float fit = Math.min(1f, TEXT / (float) Math.max(1, width));
        pose.pushPose();
        pose.translate(centre, y, 0);
        pose.scale(fit, fit, 1);
        font.drawInBatch(text, -width / 2f, 0, GOLD, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        pose.popPose();
    }
}
