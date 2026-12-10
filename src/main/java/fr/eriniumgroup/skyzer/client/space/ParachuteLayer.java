package fr.eriniumgroup.skyzer.client.space;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.eriniumgroup.skyzer.space.equipment.MobilityServer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** Voile au-dessus d'un joueur dont le parachute est ouvert. */
public final class ParachuteLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    /** Hauteur de l'origine du modèle de joueur au-dessus de ses pieds, dans le repère des couches. */
    static final float FEET = 1.501f;

    public ParachuteLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        ClientEquipmentCache.Entry entry = ClientEquipmentCache.get(player.getId());
        if (entry == null || (entry.flags() & MobilityServer.FLAG_PARACHUTE) == 0 || player.isInvisible()) {
            return;
        }
        pose.pushPose();
        pose.translate(0, FEET, 0);
        pose.scale(-1, -1, 1);
        GeoMesh.PARACHUTE.draw(pose, buffers, RenderType.entityCutoutNoCull(GeoMesh.PARACHUTE.texture()), light, b -> true);
        pose.popPose();
    }
}
