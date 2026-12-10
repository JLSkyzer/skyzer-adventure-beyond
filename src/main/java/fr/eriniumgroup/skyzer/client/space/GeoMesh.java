package fr.eriniumgroup.skyzer.client.space;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.util.RenderUtils;

import java.util.function.Predicate;

/**
 * Dessine un fichier GeckoLib hors d'une entité GeckoLib (fusée, parachute, météore, équipement porté). Repère du
 * fichier : en blocs, y vers le haut, le sol à 0, l'avant vers -z.
 */
final class GeoMesh {

    private final ResourceLocation model;
    private final ResourceLocation texture;
    private final ResourceLocation glow;

    private GeoMesh(String name, String textures) {
        model = SkyzerBeyond.id("geo/entity/" + name + ".geo.json");
        texture = SkyzerBeyond.id(textures + name + ".png");
        glow = SkyzerBeyond.id(textures + name + "_glowmask.png");
    }

    static final GeoMesh ROCKET = new GeoMesh("tier_5_rocket", "textures/entity/rocket/");
    static final GeoMesh PARACHUTE = new GeoMesh("parachute", "textures/entity/");
    static final GeoMesh METEOR = new GeoMesh("fusionite_meteor", "textures/entity/");
    static final GeoMesh GEAR = new GeoMesh("space_gear", "textures/entity/");

    ResourceLocation texture() {
        return texture;
    }

    /** Les boîtes des os retenus par {@code bones}, avec le type de rendu donné (texture de base). */
    void draw(PoseStack pose, MultiBufferSource buffers, RenderType type, int light, Predicate<String> bones) {
        BakedGeoModel baked = GeckoLibCache.getBakedModels().get(model);
        if (baked == null) {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(type);
        for (GeoBone bone : baked.topLevelBones()) {
            bone(pose, buffer, bone, light, bones);
        }
    }

    /** Repasse les pixels lumineux, en pleine lumière. N'appeler que pour un modèle qui a un glowmask. */
    void glow(PoseStack pose, MultiBufferSource buffers, Predicate<String> bones) {
        draw(pose, buffers, RenderType.eyes(glow), LightTexture.FULL_BRIGHT, bones);
    }

    private static void bone(PoseStack pose, VertexConsumer buffer, GeoBone bone, int light, Predicate<String> bones) {
        pose.pushPose();
        RenderUtils.prepMatrixForBone(pose, bone);
        if (bones.test(bone.getName())) {
            for (GeoCube cube : bone.getCubes()) {
                cube(pose, buffer, cube, light);
            }
        }
        for (GeoBone child : bone.getChildBones()) {
            bone(pose, buffer, child, light, bones);
        }
        pose.popPose();
    }

    private static void cube(PoseStack pose, VertexConsumer buffer, GeoCube cube, int light) {
        pose.pushPose();
        RenderUtils.translateToPivotPoint(pose, cube);
        RenderUtils.rotateMatrixAroundCube(pose, cube);
        RenderUtils.translateAwayFromPivotPoint(pose, cube);
        Matrix4f matrix = pose.last().pose();
        Matrix3f normals = pose.last().normal();
        for (GeoQuad quad : cube.quads()) {
            if (quad == null) {
                continue;
            }
            Vector3f n = normals.transform(new Vector3f(quad.normal()));
            RenderUtils.fixInvertedFlatCube(cube, n);
            for (GeoVertex v : quad.vertices()) {
                Vector4f p = matrix.transform(new Vector4f(v.position().x(), v.position().y(), v.position().z(), 1));
                buffer.vertex(p.x(), p.y(), p.z(), 1, 1, 1, 1, v.texU(), v.texV(), OverlayTexture.NO_OVERLAY, light,
                        n.x(), n.y(), n.z());
            }
        }
        pose.popPose();
    }
}
