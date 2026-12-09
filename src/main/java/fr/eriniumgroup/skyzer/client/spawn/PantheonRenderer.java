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
            float x = (column - (columns - 1) / 2f) * 46 - 20;
            Component title = Component.translatable("skyzer_beyond.leaderboard." + b.getKey());
            font.drawInBatch(title, x, -34, GOLD, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
            int row = 0;
            for (PantheonBlockEntity.Line l : b.getValue()) {
                font.drawInBatch((row + 1) + ". " + l.name(), x, -22 + row * 10, WHITE, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
                font.drawInBatch(l.valueText(), x + 6, -22 + row * 10 + 0f, GOLD, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, 0);
                row++;
            }
            column++;
        }
        pose.popPose();
    }
}
