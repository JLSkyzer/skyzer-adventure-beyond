package fr.eriniumgroup.skyzer.client.vigie;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.eriniumgroup.skyzer.vigie.VigieBlock;
import fr.eriniumgroup.skyzer.vigie.VigieBlockEntity;
import fr.eriniumgroup.skyzer.vigie.logic.Condition;
import fr.eriniumgroup.skyzer.vigie.logic.OutputMode;
import fr.eriniumgroup.skyzer.vigie.logic.QuantityFormat;
import fr.eriniumgroup.skyzer.vigie.logic.VigieSettings;
import fr.eriniumgroup.skyzer.vigie.logic.Watch;
import fr.eriniumgroup.skyzer.vigie.logic.WatchedItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Matrix4f;

/**
 * Écran sur la face : objet, quantité et seuil, liseré vert quand la Vigie émet. Rendu natif en pleine lumière.
 *
 * <p>Zone : l'ouverture 12 x 10 du cadre du modèle, centrée sur la face avant et en retrait d'un demi-pixel. Le repère de
 * dessin est en pixels du modèle, origine au centre de la face, x vers la droite du spectateur, y vers le bas.
 */
public final class VigieRenderer implements BlockEntityRenderer<VigieBlockEntity> {

    private static final float HALF_W = 6, HALF_H = 5;
    private static final int BACKGROUND = 0xFF04040F;
    private static final int CYAN = 0xFF38BDF8;
    private static final int ACTIVE = 0xFF34D399;
    private static final int IDLE = 0xFF484F58;
    private static final int OFFLINE = 0xFFEF4444;
    private static final int CYCLE_TICKS = 40;

    private final Font font;

    public VigieRenderer(BlockEntityRendererProvider.Context ctx) {
        this.font = ctx.getFont();
    }

    @Override
    public int getViewDistance() {
        return 32;
    }

    @Override
    public void render(VigieBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null || !be.getBlockState().hasProperty(VigieBlock.FACING)) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - be.getBlockState().getValue(VigieBlock.FACING).toYRot()));
        pose.translate(0, 0, -0.5 + 0.49 / 16); // juste devant la dalle d'écran, au fond du cadre
        pose.scale(-1 / 16f, -1 / 16f, 1 / 16f);

        VertexConsumer quads = buffers.getBuffer(RenderType.textBackground());
        quad(quads, pose, -HALF_W, -HALF_H, HALF_W, HALF_H, 0, BACKGROUND);
        border(quads, pose, be.signal() > 0 ? ACTIVE : IDLE);

        if (be.disabled()) {
            text(pose, buffers, I18n.get("skyzer_beyond.vigie.disabled"), 0, 0.22f, IDLE);
        } else if (!be.online()) {
            text(pose, buffers, I18n.get("skyzer_beyond.vigie.offline"), 0, 0.28f, OFFLINE);
        } else {
            content(be, pose, buffers);
        }
        pose.popPose();
    }

    private void content(VigieBlockEntity be, PoseStack pose, MultiBufferSource buffers) {
        VigieSettings s = be.settings();
        long[] counts = be.displayCounts();
        int conditions = s.conditions().size();
        boolean analog = s.mode() == OutputMode.ANALOG && s.analogItem().isPresent();
        int pages = conditions + (analog ? 1 : 0);
        if (pages == 0 || counts.length < pages) {
            return;
        }
        int i = (int) ((be.getLevel().getGameTime() / CYCLE_TICKS) % pages);
        WatchedItem item;
        String line;
        if (i < conditions) {
            Condition c = s.conditions().get(i);
            item = c.item();
            line = c.op().symbol() + " " + QuantityFormat.compact(c.threshold());
        } else {
            item = s.analogItem().get();
            line = QuantityFormat.compact(s.analogMin()) + "-" + QuantityFormat.compact(s.analogMax());
        }
        icon(be, pose, buffers, item);
        text(pose, buffers, QuantityFormat.compact(counts[i]), 1.4f, 0.3f, CYAN);
        text(pose, buffers, line, 3.6f, 0.2f, be.signal() > 0 ? ACTIVE : IDLE);
    }

    private static void icon(VigieBlockEntity be, PoseStack pose, MultiBufferSource buffers, WatchedItem w) {
        Item item = ForgeRegistries.ITEMS.getValue(Watch.shown(w.item()));
        if (item == null || item == Items.AIR) {
            return;
        }
        ItemStack stack = new ItemStack(item);
        w.nbt().ifPresent(t -> stack.setTag(t.copy()));
        pose.pushPose();
        pose.translate(0, -2.1, -0.1);
        pose.mulPose(Axis.XP.rotationDegrees(180)); // repère d'icône : y vers le haut, z vers le spectateur
        // aplati comme une icône d'inventaire ; mulPoseMatrix laisse les normales (éclairage) intactes
        pose.mulPoseMatrix(new Matrix4f().scaling(5f, 5f, 0.01f));
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.GUI, LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, pose, buffers, be.getLevel(), 0);
        pose.popPose();
    }

    private void text(PoseStack pose, MultiBufferSource buffers, String s, float centerY, float scale, int color) {
        int w = font.width(s);
        float fitted = w == 0 ? scale : Math.min(scale, (2 * HALF_W - 1) / w);
        pose.pushPose();
        pose.translate(0, centerY, -0.05);
        pose.scale(fitted, fitted, 1);
        font.drawInBatch(s, -w / 2f, -font.lineHeight / 2f, color, false, pose.last().pose(), buffers,
                Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private static void border(VertexConsumer quads, PoseStack pose, int color) {
        float t = 0.35f;
        quad(quads, pose, -HALF_W, -HALF_H, HALF_W, -HALF_H + t, -0.01f, color);
        quad(quads, pose, -HALF_W, HALF_H - t, HALF_W, HALF_H, -0.01f, color);
        quad(quads, pose, -HALF_W, -HALF_H + t, -HALF_W + t, HALF_H - t, -0.01f, color);
        quad(quads, pose, HALF_W - t, -HALF_H + t, HALF_W, HALF_H - t, -0.01f, color);
    }

    /** Rectangle plein ; même ordre de sommets que les glyphes de la police (face visible du spectateur). */
    private static void quad(VertexConsumer c, PoseStack pose, float x0, float y0, float x1, float y1, float z, int argb) {
        Matrix4f m = pose.last().pose();
        int a = argb >>> 24, r = argb >> 16 & 0xFF, g = argb >> 8 & 0xFF, b = argb & 0xFF;
        c.vertex(m, x0, y0, z).color(r, g, b, a).uv2(LightTexture.FULL_BRIGHT).endVertex();
        c.vertex(m, x0, y1, z).color(r, g, b, a).uv2(LightTexture.FULL_BRIGHT).endVertex();
        c.vertex(m, x1, y1, z).color(r, g, b, a).uv2(LightTexture.FULL_BRIGHT).endVertex();
        c.vertex(m, x1, y0, z).color(r, g, b, a).uv2(LightTexture.FULL_BRIGHT).endVertex();
    }
}
