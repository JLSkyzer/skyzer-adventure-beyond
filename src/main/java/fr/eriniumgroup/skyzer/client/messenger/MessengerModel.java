package fr.eriniumgroup.skyzer.client.messenger;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Modèle du Messager (source : {@code art/modeles/blocs/}). Les rotors, {@code rotor_left} et {@code rotor_right}, sont
 * animés ; texture 64 x 64 et masque lumineux {@code messenger_glowmask.png}, dessiné par une seconde passe.
 */
public final class MessengerModel {

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(SkyzerBeyond.id("messenger"), "main");

    private final ModelPart root;
    private final ModelPart rotorLeft;
    private final ModelPart rotorRight;

    public MessengerModel(ModelPart root) {
        this.root = root;
        this.rotorLeft = root.getChild("rotor_left");
        this.rotorRight = root.getChild("rotor_right");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition body = partdefinition.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -6.0F, -3.0F, 6.0F, 6.0F, 6.0F, new CubeDeformation(0.0F))
                .texOffs(24, 0).addBox(-3.0F, 0.0F, -2.0F, 5.0F, 5.0F, 5.0F, new CubeDeformation(0.0F))
                .texOffs(44, 0).addBox(-11.5F, -7.0F, -4.0F, 1.0F, 1.0F, 8.0F, new CubeDeformation(0.0F))
                .texOffs(44, 0).addBox(10.5F, -7.0F, -4.0F, 1.0F, 1.0F, 8.0F, new CubeDeformation(0.0F))
                .texOffs(18, 12).addBox(-1.0F, -6.0F, 3.0F, 1.0F, 4.0F, 2.0F, new CubeDeformation(0.0F))
                .texOffs(24, 12).addBox(-4.0F, -4.0F, -1.0F, 1.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
                .texOffs(24, 12).addBox(3.0F, -4.0F, -1.0F, 1.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
                .texOffs(32, 12).addBox(-1.0F, -7.0F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
                .texOffs(44, 12).addBox(-4.0F, -1.0F, 0.0F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(44, 12).addBox(3.0F, -1.0F, 0.0F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(48, 12).addBox(-2.0F, -5.0F, -4.0F, 4.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(58, 12).addBox(-1.0F, -10.0F, 1.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(0, 21).addBox(-1.5F, -12.0F, 0.5F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
                .texOffs(8, 21).addBox(-5.0F, -3.0F, -1.0F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
                .texOffs(8, 21).addBox(4.0F, -3.0F, -1.0F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
                .texOffs(16, 21).addBox(-7.0F, -6.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
                .texOffs(16, 21).addBox(5.0F, -6.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
                .texOffs(24, 21).addBox(-1.0F, -4.0F, -5.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(38, 21).addBox(-10.5F, -7.0F, 4.0F, 9.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(38, 21).addBox(1.5F, -7.0F, 4.0F, 9.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(38, 21).addBox(-10.5F, -7.0F, -5.0F, 9.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(38, 21).addBox(1.5F, -7.0F, -5.0F, 9.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(58, 21).addBox(-5.0F, -6.0F, 0.0F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(58, 21).addBox(3.0F, -6.0F, 0.0F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(0, 25).addBox(-1.0F, -4.0F, -6.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 20.0F, 0.0F));
        PartDefinition rotor_left = partdefinition.addOrReplaceChild("rotor_left", CubeListBuilder.create().texOffs(0, 12).addBox(-0.5F, -1.0F, -4.0F, 1.0F, 1.0F, 8.0F, new CubeDeformation(0.0F))
                .texOffs(30, 21).addBox(-1.0F, -1.5F, -1.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
                .texOffs(4, 25).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(8, 25).addBox(-4.0F, -1.0F, -0.5F, 8.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(-6.0F, 13.0F, 0.0F));
        PartDefinition rotor_right = partdefinition.addOrReplaceChild("rotor_right", CubeListBuilder.create().texOffs(0, 12).addBox(-0.5F, -1.0F, -4.0F, 1.0F, 1.0F, 8.0F, new CubeDeformation(0.0F))
                .texOffs(30, 21).addBox(-1.0F, -1.5F, -1.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
                .texOffs(4, 25).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(8, 25).addBox(-4.0F, -1.0F, -0.5F, 8.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(6.0F, 13.0F, 0.0F));
        return LayerDefinition.create(meshdefinition, 64, 64);
    }

    /** Fait tourner les rotors en sens contraires ({@code ageTicks} fractionnaire). */
    public void setupAnim(float ageTicks) {
        float a = ageTicks * 1.4F;
        rotorLeft.yRot = a;
        rotorRight.yRot = -a;
    }

    public void render(PoseStack pose, VertexConsumer buffer, int light, int overlay) {
        root.render(pose, buffer, light, overlay);
    }
}
