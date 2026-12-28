package fr.eriniumgroup.skyzer.client.web;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntBinaryOperator;

/**
 * Dessine l'icône d'un objet comme dans l'inventaire (volume, teintes, ombres), en calcul pur : les faces du modèle sont remplies point
 * par point. Rien n'est dessiné par OpenGL, donc aucun état du jeu ne peut vider l'image. Un objet dessiné par du code (coffre, bannière,
 * bouclier) passe par le même calcul : son code écrit ses faces dans {@link Faces} au lieu de l'écran.
 */
final class ItemRaster {

    /** Côté du PNG, et points calculés par point rendu (bords lissés). */
    private static final int SIZE = 64, FINE = 2, WIDE = SIZE * FINE;

    private final int[] color = new int[WIDE * WIDE];
    private final float[] depth = new float[WIDE * WIDE];
    private int drawn;

    /** Une texture à lire point par point. */
    private record Skin(int width, int height, IntBinaryOperator texel) {}

    /** Un sommet : place à l'écran, place dans la texture (0 à 1), couleur RVB. */
    private record Corner(Vector3f at, float u, float v, int tint) {}

    private ItemRaster() {
        Arrays.fill(depth, Float.NEGATIVE_INFINITY);
    }

    /** PNG 64×64, ou {@code null} si l'objet n'a pas de faces à dessiner. Fil de rendu seulement. */
    @Nullable
    static byte[] png(ItemStack stack) throws IOException {
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = mc.getItemRenderer().getModel(stack, null, null, 0);
        ItemRaster r = new ItemRaster();
        if (model.isCustomRenderer()) {
            r.coded(stack, model);
            return r.drawn == 0 ? null : r.encoded();
        }
        PoseStack pose = centred();
        BakedModel whole = model;
        model = model.applyTransform(ItemDisplayContext.GUI, pose, false);
        pose.translate(-.5f, -.5f, -.5f);
        RandomSource random = RandomSource.create();
        for (BakedModel pass : model.getRenderPasses(stack, true)) {
            for (int side = 0; side <= 6; side++) {
                random.setSeed(42);
                for (BakedQuad q : pass.getQuads(null, side == 6 ? null : Direction.from3DDataValue(side), random)) {
                    r.quad(q, pose.last().pose(), q.isTinted() ? mc.getItemColors().getColor(stack, q.getTintIndex()) : -1, model.usesBlockLight());
                }
            }
        }
        if (r.drawn == 0) {
            r.coded(stack, whole);
        }
        return r.drawn == 0 ? null : r.encoded();
    }

    private static PoseStack centred() {
        PoseStack pose = new PoseStack();
        pose.translate(WIDE / 2f, WIDE / 2f, 0);
        pose.scale(WIDE, WIDE, WIDE);
        return pose;
    }

    /** Fait dessiner l'objet par le jeu, dans nos listes de faces : les mods qui se greffent sur ce dessin (CodeChickenLib) sont servis aussi. */
    private void coded(ItemStack stack, BakedModel model) {
        boolean solid = model.usesBlockLight();
        Map<RenderType, Faces> all = new LinkedHashMap<>();
        MultiBufferSource into = type -> all.computeIfAbsent(type, t -> new Faces());
        Minecraft.getInstance().getItemRenderer().render(stack, ItemDisplayContext.GUI, false, centred(), into, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, model);
        all.forEach((type, faces) -> {
            if (type.mode() != VertexFormat.Mode.QUADS || faces.corners.size() < 4 || type.toString().contains("glint")) {
                return; // traits, et reflet des objets enchantés
            }
            try (NativeImage image = texture(type)) {
                if (image == null) {
                    return;
                }
                Skin skin = new Skin(image.getWidth(), image.getHeight(), image::getPixelRGBA);
                for (int i = 0; i + 3 < faces.corners.size(); i += 4) {
                    face(faces.corners.subList(i, i + 4), skin, solid);
                }
            }
        });
    }

    /** Copie de la texture qu'utilise ce rendu : les atlas des coffres et des bannières n'existent que dans la carte graphique. */
    @Nullable
    private static NativeImage texture(RenderType type) {
        type.setupRenderState();
        int id = RenderSystem.getShaderTexture(0);
        type.clearRenderState();
        int before = GlStateManager._getInteger(GL11.GL_TEXTURE_BINDING_2D);
        RenderSystem.bindTexture(id);
        try {
            int w = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH), h = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            if (id == 0 || w <= 0 || h <= 0) {
                return null;
            }
            NativeImage image = new NativeImage(w, h, false);
            image.downloadTexture(0, false);
            return image;
        } finally {
            RenderSystem.bindTexture(before);
        }
    }

    private void face(List<Corner> c, Skin skin, boolean solid) {
        Vector3f[] at = new Vector3f[4];
        float[] u = new float[4], v = new float[4];
        for (int i = 0; i < 4; i++) {
            at[i] = c.get(i).at;
            u[i] = c.get(i).u * skin.width;
            v[i] = c.get(i).v * skin.height;
        }
        Vector3f normal = new Vector3f(at[2]).sub(at[0]).cross(new Vector3f(at[3]).sub(at[1]));
        if (Math.abs(normal.z) < 1e-4f) {
            return;
        }
        normal.normalize(normal.z < 0 ? -1 : 1); // certains rendus montrent leurs deux côtés ; la profondeur trie
        fill(skin, at, u, v, c.get(0).tint, solid ? light(normal) : 1);
    }

    private void quad(BakedQuad q, Matrix4f pose, int tint, boolean solid) {
        int[] raw = q.getVertices();
        int stride = raw.length / 4;
        TextureAtlasSprite sprite = q.getSprite();
        float du = sprite.getU1() - sprite.getU0(), dv = sprite.getV1() - sprite.getV0();
        Vector3f[] at = new Vector3f[4];
        float[] u = new float[4], v = new float[4];
        for (int i = 0; i < 4; i++) {
            int o = i * stride;
            at[i] = pose.transformPosition(new Vector3f(Float.intBitsToFloat(raw[o]), Float.intBitsToFloat(raw[o + 1]), Float.intBitsToFloat(raw[o + 2])));
            u[i] = (Float.intBitsToFloat(raw[o + 4]) - sprite.getU0()) / du * sprite.contents().width();
            v[i] = (Float.intBitsToFloat(raw[o + 5]) - sprite.getV0()) / dv * sprite.contents().height();
        }
        Vector3f normal = new Vector3f(at[2]).sub(at[0]).cross(new Vector3f(at[3]).sub(at[1]));
        if (normal.z <= 0 || normal.lengthSquared() < 1e-6f) {
            return; // de dos, ou vue par la tranche
        }
        normal.normalize();
        fill(new Skin(sprite.contents().width(), sprite.contents().height(), (x, y) -> sprite.getPixelRGBA(0, x, y)), at, u, v, tint, solid && q.isShade() ? light(normal) : 1);
    }

    /** Le dessus clair, la gauche moyenne, la droite sombre : comme dans l'inventaire. */
    private static float light(Vector3f normal) {
        return Mth.clamp(.72f + .3f * (-.3f * normal.x + .9f * normal.y + .35f * normal.z), .4f, 1);
    }

    private void fill(Skin skin, Vector3f[] at, float[] u, float[] v, int tint, float light) {
        triangle(skin, at, u, v, 0, 1, 2, tint, light);
        triangle(skin, at, u, v, 0, 2, 3, tint, light);
    }

    private void triangle(Skin skin, Vector3f[] at, float[] u, float[] v, int a, int b, int c, int tint, float light) {
        float area = (at[b].x - at[a].x) * (at[c].y - at[a].y) - (at[c].x - at[a].x) * (at[b].y - at[a].y);
        if (Math.abs(area) < 1e-4f) {
            return;
        }
        int w = skin.width, h = skin.height;
        int left = Math.max(0, Mth.floor(Math.min(at[a].x, Math.min(at[b].x, at[c].x)))), right = Math.min(WIDE - 1, Mth.ceil(Math.max(at[a].x, Math.max(at[b].x, at[c].x))));
        int low = Math.max(0, Mth.floor(Math.min(at[a].y, Math.min(at[b].y, at[c].y)))), high = Math.min(WIDE - 1, Mth.ceil(Math.max(at[a].y, Math.max(at[b].y, at[c].y))));
        for (int y = low; y <= high; y++) {
            for (int x = left; x <= right; x++) {
                float px = x + .5f, py = y + .5f;
                float kb = ((px - at[a].x) * (at[c].y - at[a].y) - (at[c].x - at[a].x) * (py - at[a].y)) / area;
                float kc = ((at[b].x - at[a].x) * (py - at[a].y) - (px - at[a].x) * (at[b].y - at[a].y)) / area, ka = 1 - kb - kc;
                if (ka < 0 || kb < 0 || kc < 0) {
                    continue;
                }
                float z = ka * at[a].z + kb * at[b].z + kc * at[c].z;
                int i = (WIDE - 1 - y) * WIDE + x;
                if (z < depth[i]) {
                    continue;
                }
                int texel = skin.texel.applyAsInt(Mth.clamp(Mth.floor(ka * u[a] + kb * u[b] + kc * u[c]), 0, w - 1), Mth.clamp(Mth.floor(ka * v[a] + kb * v[b] + kc * v[c]), 0, h - 1));
                int alpha = texel >>> 24;
                if (alpha < 26) {
                    continue;
                }
                // NativeImage range les couleurs en ABGR ; les teintes du jeu sont en RVB
                float red = (texel & 255) * (tint >> 16 & 255) / 255f * light, green = (texel >> 8 & 255) * (tint >> 8 & 255) / 255f * light,
                        blue = (texel >> 16 & 255) * (tint & 255) / 255f * light, k = alpha / 255f, under = (color[i] >>> 24) / 255f * (1 - k), all = k + under;
                color[i] = Math.round(all * 255) << 24 | mix(blue, color[i] >> 16 & 255, k, under, all) << 16 | mix(green, color[i] >> 8 & 255, k, under, all) << 8 | mix(red, color[i] & 255, k, under, all);
                depth[i] = z;
                drawn++;
            }
        }
    }

    /** Retient les sommets écrits par le code d'un objet, au lieu de les dessiner. */
    private static final class Faces implements VertexConsumer {

        private final List<Corner> corners = new ArrayList<>();
        private Vector3f at = new Vector3f();
        private float u, v;
        private int tint = -1, usual = -1;

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            at = new Vector3f((float) x, (float) y, (float) z);
            return this;
        }

        @Override
        public VertexConsumer color(int r, int g, int b, int a) {
            tint = r << 16 | g << 8 | b;
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            this.u = u;
            this.v = v;
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            return this;
        }

        @Override
        public void endVertex() {
            corners.add(new Corner(at, u, v, tint));
            tint = usual;
        }

        @Override
        public void defaultColor(int r, int g, int b, int a) {
            tint = usual = r << 16 | g << 8 | b;
        }

        @Override
        public void unsetDefaultColor() {
            tint = usual = -1;
        }
    }

    private static int mix(float over, int below, float k, float under, float all) {
        return Mth.clamp(Math.round((over * k + below * under) / all), 0, 255);
    }

    private byte[] encoded() throws IOException {
        try (NativeImage image = new NativeImage(SIZE, SIZE, false)) {
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    int a = 0, r = 0, g = 0, b = 0;
                    for (int i = 0; i < FINE * FINE; i++) {
                        int c = color[(y * FINE + i / FINE) * WIDE + x * FINE + i % FINE], k = c >>> 24;
                        a += k;
                        r += (c & 255) * k;
                        g += (c >> 8 & 255) * k;
                        b += (c >> 16 & 255) * k;
                    }
                    image.setPixelRGBA(x, y, a == 0 ? 0 : a / (FINE * FINE) << 24 | b / a << 16 | g / a << 8 | r / a);
                }
            }
            return image.asByteArray();
        }
    }
}
