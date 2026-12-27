package fr.eriniumgroup.skyzer.client.warehouse;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;

/**
 * Le Porteur, en boîtes de matière : chaque matière est un carreau 16 × 16 de {@code textures/entity/porter.png}, à raison
 * de 16 pixels par bloc. Unités en blocs, l'avant est vers +Z, l'origine est au centre du sol de la case.
 */
final class PorterModel {

    /** Matières, dans l'ordre des carreaux de la texture (4 par rangée). */
    enum Skin {
        SHELL, GOLD, CHROME, PALE, CUP, DARK, AMBER, RED, CREST;

        final float u = ordinal() % 4 / 4F, v = ordinal() / 4 / 4F;
        /** Éclaire par elle-même. */
        final boolean lit() {
            return this == AMBER || this == RED;
        }
    }

    /** Sol de la case au-dessus du bas du bloc : le dessus du rail. */
    private static final float RAIL = 0.06F;
    /** Hauteur de la tête repliée, puis d'une tête servant le niveau n : n + {@link #SERVE}. */
    private static final float REST = 0.70F, SERVE = 0.55F;

    private PorterModel() {}

    static float headY(float mast) {
        return RAIL + (mast < 1 ? REST + (1 + SERVE - REST) * mast : mast + SERVE);
    }

    static float trayY() {
        return RAIL + 0.44F;
    }

    /** Distance du bout de la ventouse au centre de la case : 0,5 touche le bloc. */
    static float reach(float arm) {
        return 0.22F + 0.28F * arm;
    }

    private static void box(PoseStack pose, VertexConsumer vc, int light, Skin s, float w, float h, float d, float x, float y, float z) {
        PoseStack.Pose p = pose.last();
        int l = s.lit() ? LightTexture.FULL_BRIGHT : light;
        float x0 = x - w / 2, x1 = x + w / 2, y0 = y - h / 2, y1 = y + h / 2, z0 = z - d / 2, z1 = z + d / 2;
        face(p, vc, l, s, Direction.UP, w, d, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
        face(p, vc, l, s, Direction.DOWN, w, d, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        face(p, vc, l, s, Direction.SOUTH, w, h, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        face(p, vc, l, s, Direction.NORTH, w, h, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
        face(p, vc, l, s, Direction.EAST, d, h, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        face(p, vc, l, s, Direction.WEST, d, h, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
    }

    /** Quatre coins dans l'ordre bas-gauche, bas-droite, haut-droite, haut-gauche. */
    private static void face(PoseStack.Pose p, VertexConsumer vc, int light, Skin s, Direction n, float w, float h, float... c) {
        boolean whole = s == Skin.CREST;
        float du = whole ? 0.25F : Math.min(0.25F, Math.max(w, 0.07F) / 4), dv = whole ? 0.25F : Math.min(0.25F, Math.max(h, 0.07F) / 4);
        float[] us = {0, du, du, 0}, vs = {dv, dv, 0, 0};
        for (int i = 0; i < 4; i++) {
            vc.vertex(p.pose(), c[i * 3], c[i * 3 + 1], c[i * 3 + 2]).color(255, 255, 255, 255).uv(s.u + us[i], s.v + vs[i])
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(p.normal(), n.getStepX(), n.getStepY(), n.getStepZ()).endVertex();
        }
    }

    /** Plateau du monte-charge : il porte le robot d'un étage à l'autre. */
    static void platform(PoseStack pose, VertexConsumer vc, int light) {
        box(pose, vc, light, Skin.DARK, .86F, .05F, .86F, 0, .025F, 0);
        box(pose, vc, light, Skin.GOLD, .90F, .03F, .90F, 0, .02F, 0);
        for (float s : new float[] {-.2813F, .2813F}) {
            box(pose, vc, light, Skin.CHROME, .0625F, .06F, .90F, s, .075F, 0);
        }
    }

    /** Chariot : châssis bordé d'or, roues, phares, plateau de la soute à l'arrière. */
    static void base(PoseStack pose, VertexConsumer vc, int light) {
        pose.pushPose();
        pose.translate(0, RAIL, 0);
        box(pose, vc, light, Skin.SHELL, .70F, .20F, .86F, 0, .19F, 0);
        box(pose, vc, light, Skin.GOLD, .74F, .035F, .90F, 0, .295F, 0);
        box(pose, vc, light, Skin.SHELL, .69F, .02F, .85F, 0, .32F, 0);
        box(pose, vc, light, Skin.SHELL, .50F, .07F, .92F, 0, .17F, 0);
        for (float s : new float[] {-.356F, .356F}) {
            box(pose, vc, light, Skin.AMBER, .012F, .035F, .20F, s, .23F, .29F);
            box(pose, vc, light, Skin.AMBER, .012F, .035F, .20F, s, .23F, -.29F);
            box(pose, vc, light, Skin.CREST, .014F, .16F, .16F, s, .195F, 0);
            for (float z : new float[] {-.28F, .28F}) {
                float x = Math.signum(s) * .33F;
                box(pose, vc, light, Skin.CHROME, .07F, .19F, .12F, x, .10F, z);
                box(pose, vc, light, Skin.CHROME, .07F, .12F, .19F, x, .10F, z);
                box(pose, vc, light, Skin.GOLD, .09F, .06F, .06F, x, .10F, z);
            }
        }
        box(pose, vc, light, Skin.AMBER, .46F, .07F, .03F, 0, .19F, .455F);
        box(pose, vc, light, Skin.RED, .10F, .05F, .02F, .22F, .19F, -.462F);
        box(pose, vc, light, Skin.RED, .10F, .05F, .02F, -.22F, .19F, -.462F);
        box(pose, vc, light, Skin.PALE, .62F, .03F, .27F, 0, .345F, -.28F);
        box(pose, vc, light, Skin.CHROME, .02F, .07F, .27F, .31F, .38F, -.28F);
        box(pose, vc, light, Skin.CHROME, .02F, .07F, .27F, -.31F, .38F, -.28F);
        box(pose, vc, light, Skin.CHROME, .62F, .07F, .02F, 0, .38F, -.415F);
        pose.popPose();
    }

    /** Mât à cinq tubes emboîtés, du sol de la soute jusqu'à la tête. */
    static void mast(PoseStack pose, VertexConsumer vc, int light, float mast) {
        float foot = RAIL + .33F, top = headY(mast) - .12F, z = .1F;
        float each = (top - foot) / 5;
        for (int i = 0; i < 5; i++) {
            float w = .17F - i * .024F, from = foot + each * i;
            // chaque tube descend dans le précédent : le mât n'a jamais de trou
            float low = Math.max(foot, from - .05F);
            for (float y = low; y < from + each; y += 1) {
                float h = Math.min(1, from + each - y);
                box(pose, vc, light, i % 2 == 0 ? Skin.PALE : Skin.CHROME, w, h, w, 0, y + h / 2, z);
            }
            box(pose, vc, light, Skin.GOLD, w + .025F, .035F, w + .025F, 0, from + each - .018F, z);
        }
    }

    /** Tête et bras : l'origine est au centre de la tête, elle regarde +Z. */
    static void head(PoseStack pose, VertexConsumer vc, int light, float arm, boolean blink) {
        box(pose, vc, light, Skin.SHELL, .34F, .32F, .34F, 0, 0, 0);
        box(pose, vc, light, Skin.GOLD, .36F, .04F, .36F, 0, .15F, 0);
        box(pose, vc, light, Skin.GOLD, .36F, .03F, .36F, 0, -.15F, 0);
        box(pose, vc, light, Skin.DARK, .30F, .14F, .012F, 0, .075F, .173F);
        for (float x : new float[] {-.07F, .07F}) {
            box(pose, vc, light, Skin.AMBER, .065F, blink ? .015F : .08F, .012F, x, .08F, .181F);
        }
        box(pose, vc, light, Skin.CHROME, .42F, .07F, .07F, 0, .03F, 0);
        box(pose, vc, light, Skin.CHROME, .13F, .13F, .03F, 0, -.075F, .175F);
        // deux tubes qui se déploient, puis la ventouse
        float tip = reach(arm), root = .10F, half = (tip - .05F - root) / 2;
        box(pose, vc, light, Skin.CHROME, .09F, .09F, half + .02F, 0, -.075F, root + half / 2);
        box(pose, vc, light, Skin.PALE, .065F, .065F, half + .02F, 0, -.075F, root + half * 1.5F);
        box(pose, vc, light, Skin.CUP, .11F, .11F, .03F, 0, -.075F, tip - .045F);
        box(pose, vc, light, Skin.CUP, .15F, .15F, .03F, 0, -.075F, tip - .015F);
    }
}
