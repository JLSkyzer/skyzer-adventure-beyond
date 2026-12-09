package fr.eriniumgroup.skyzer.client.messenger;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Modèle du Messager. <b>PROVISOIRE</b> : trois cubes construits en code (corps et deux rotors) en attendant le modèle
 * Blockbench validé par Killian (plan M4, tâche 3). Les parties nommées {@code body}, {@code rotor_left} et
 * {@code rotor_right} sont celles que le modèle définitif gardera ; texture 64 x 32 générée par
 * {@code tools/art/texture_messager_provisoire.py}.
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
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -6.0F, -3.0F, 6.0F, 6.0F, 6.0F),
                PartPose.offset(0.0F, 20.0F, 0.0F));
        root.addOrReplaceChild("rotor_left", CubeListBuilder.create().texOffs(0, 12).addBox(-3.0F, -0.5F, -3.0F, 6.0F, 1.0F, 6.0F),
                PartPose.offset(-6.0F, 13.0F, 0.0F));
        root.addOrReplaceChild("rotor_right", CubeListBuilder.create().texOffs(0, 19).addBox(-3.0F, -0.5F, -3.0F, 6.0F, 1.0F, 6.0F),
                PartPose.offset(6.0F, 13.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 32);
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
