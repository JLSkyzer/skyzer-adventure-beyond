package fr.eriniumgroup.skyzer.client.space;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;

/** Volume provisoire de la fusée de rang 5 (racine {@code main}, exigée par le rendu d'Ad Astra). */
public final class SkyzerRocketModel {

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(SkyzerBeyond.id("tier_5_rocket"), "main");

    private SkyzerRocketModel() {}

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("main", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-8, -96, -8, 16, 96, 16), PartPose.offset(0, 24, 0));
        return LayerDefinition.create(mesh, 64, 128);
    }
}
