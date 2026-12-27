package fr.eriniumgroup.skyzer.client.warehouse;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.eriniumgroup.skyzer.warehouse.craft.Card;
import fr.eriniumgroup.skyzer.warehouse.craft.CraftStationBlock;
import fr.eriniumgroup.skyzer.warehouse.craft.CraftStationBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.WorkBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * La Station au travail (S8.1) : les ingrédients sont posés en grille sur le plateau, se rejoignent sous la lampe, et le
 * résultat s'élève. Tout se déduit de la carte et du début du geste : le serveur n'envoie rien pendant l'animation.
 */
public final class CraftStationRenderer implements BlockEntityRenderer<CraftStationBlockEntity> {

    /** Hauteur du plateau, pas de la grille, en blocs ; parts du geste où les objets se rejoignent puis où le résultat sort. */
    private static final double TOP = 13.2 / 16, STEP = 4.2 / 16;
    private static final float JOIN = .35F, MADE = .6F;

    private final ItemRenderer items;

    public CraftStationRenderer(BlockEntityRendererProvider.Context ctx) {
        items = ctx.getItemRenderer();
    }

    @Override
    public int getViewDistance() {
        return 32;
    }

    @Override
    public void render(CraftStationBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        WorkBlockEntity.Ticket t = be.ticket();
        if (t == null || be.getLevel() == null || !be.getBlockState().hasProperty(CraftStationBlock.FACING)) {
            return;
        }
        float p = be.startedAt() < 0 ? 0 : Mth.clamp((be.getLevel().getGameTime() - be.startedAt() + partial) / CraftStationBlockEntity.GESTURE, 0, 1);
        pose.pushPose();
        pose.translate(.5, TOP, .5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - be.getBlockState().getValue(CraftStationBlock.FACING).toYRot()));
        if (p < MADE) {
            float join = Mth.clamp((p - JOIN) / (MADE - JOIN), 0, 1), near = 1 - join * join;
            List<Card.Part<ItemKey>> in = t.card().inputs();
            for (int i = 0; i < in.size(); i++) {
                if (in.get(i) != null) {
                    pose.pushPose();
                    pose.translate((1 - i % 3) * STEP * near, .02 + .12 * join, (1 - i / 3) * STEP * near);
                    pose.mulPose(Axis.YP.rotationDegrees(join * 180));
                    pose.mulPose(Axis.XP.rotationDegrees(90));
                    draw(be, in.get(i).key(), .3F * (1 - .45F * join), pose, buffers, light);
                    pose.popPose();
                }
            }
        } else {
            float out = (p - MADE) / (1 - MADE), grow = Math.min(1, out * 3);
            pose.translate(0, .14 + .12 * Mth.sin(out * Mth.HALF_PI), 0);
            pose.mulPose(Axis.YP.rotationDegrees(180 + 120 * out));
            draw(be, t.card().result().key(), .42F * grow, pose, buffers, light);
        }
        pose.popPose();
    }

    private void draw(CraftStationBlockEntity be, ItemKey key, float size, PoseStack pose, MultiBufferSource buffers, int light) {
        ItemStack s = key.stack(1);
        BlockPos pos = be.getBlockPos();
        pose.scale(size, size, size);
        items.renderStatic(s, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, be.getLevel(), (int) pos.asLong());
    }
}
