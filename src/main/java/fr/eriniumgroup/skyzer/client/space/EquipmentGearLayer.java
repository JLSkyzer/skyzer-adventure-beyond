package fr.eriniumgroup.skyzer.client.space;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.Space;
import fr.eriniumgroup.skyzer.space.equipment.Appearance;
import fr.eriniumgroup.skyzer.space.equipment.EquipmentRules;
import fr.eriniumgroup.skyzer.space.suit.FusionSuitItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;

import java.util.Set;

/**
 * Ce que l'Équipement ajoute sur le joueur : masque, harnais, réservoirs, propulseur et doublure, avec l'apparence
 * « combinaison » ; et les liserés lumineux de la combinaison de Fusion, quelle que soit l'apparence.
 */
public final class EquipmentGearLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    private static final ResourceLocation GLOW_OUTER =
            SkyzerBeyond.id("textures/models/armor/fusion_suit_layer_1_glowmask.png");
    private static final ResourceLocation GLOW_INNER =
            SkyzerBeyond.id("textures/models/armor/fusion_suit_layer_2_glowmask.png");

    private final HumanoidModel<AbstractClientPlayer> inner;
    private final HumanoidModel<AbstractClientPlayer> outer;

    public EquipmentGearLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent,
                              EntityModelSet models) {
        super(parent);
        inner = new HumanoidModel<>(models.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR));
        outer = new HumanoidModel<>(models.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        if (!Space.clientActive || player.isInvisible()) {
            return;
        }
        fusionGlow(pose, buffers, player);
        ClientEquipmentCache.Entry entry = ClientEquipmentCache.get(player.getId());
        if (entry == null || entry.gear() == 0 || entry.appearance() != Appearance.SUIT) {
            return;
        }
        int gear = entry.gear();
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        // un casque ou un plastron porté : le masque et les sangles avancent d'un pixel, le dos recule d'autant
        float mask = ClientEquipmentCache.shown(player, EquipmentSlot.HEAD).isEmpty() ? 0 : 1;
        float chest = ClientEquipmentCache.shown(player, EquipmentSlot.CHEST).isEmpty() ? 0 : 1;
        if ((gear & EquipmentRules.GEAR_MASK) != 0) {
            piece(pose, buffers, light, model.head, -mask, Set.of("mask"));
        }
        if ((gear & EquipmentRules.GEAR_HARNESS) != 0) {
            piece(pose, buffers, light, model.body, -chest, Set.of("harness"));
            piece(pose, buffers, light, model.body, chest, Set.of("hose"));
        }
        if ((gear & EquipmentRules.GEAR_TANK_A) != 0) {
            piece(pose, buffers, light, model.body, chest, Set.of("tank_a"));
        }
        if ((gear & EquipmentRules.GEAR_TANK_B) != 0) {
            piece(pose, buffers, light, model.body, chest, Set.of("tank_b"));
        }
        if ((gear & EquipmentRules.GEAR_PROPULSOR) != 0) {
            piece(pose, buffers, light, model.body, chest, Set.of("propulsor"));
        }
        if ((gear & EquipmentRules.GEAR_THERMAL) != 0) {
            piece(pose, buffers, light, model.body, 0, Set.of("collar"));
            piece(pose, buffers, light, model.leftArm, 0, Set.of("cuff_left"));
            piece(pose, buffers, light, model.rightArm, 0, Set.of("cuff_right"));
        }
    }

    /** Accroche des os du fichier à un membre : il les suit (accroupissement, balancement). {@code depth} en pixels. */
    private static void piece(PoseStack pose, MultiBufferSource buffers, int light, ModelPart part, float depth,
                              Set<String> bones) {
        PartPose rest = part.getInitialPose();
        pose.pushPose();
        part.translateAndRotate(pose);
        pose.translate(-rest.x / 16, -rest.y / 16 + ParachuteLayer.FEET, (-rest.z + depth) / 16);
        pose.scale(-1, -1, 1);
        // translucide : la vitre du masque
        GeoMesh.GEAR.draw(pose, buffers, RenderType.entityTranslucent(GeoMesh.GEAR.texture()), light, bones::contains);
        GeoMesh.GEAR.glow(pose, buffers, bones::contains);
        pose.popPose();
    }

    private void fusionGlow(PoseStack pose, MultiBufferSource buffers, AbstractClientPlayer player) {
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET}) {
            if (!(ClientEquipmentCache.shown(player, slot).getItem() instanceof FusionSuitItem)) {
                continue;
            }
            boolean legs = slot == EquipmentSlot.LEGS;
            HumanoidModel<AbstractClientPlayer> armor = legs ? inner : outer;
            getParentModel().copyPropertiesTo(armor);
            armor.setAllVisible(false);
            armor.head.visible = armor.hat.visible = slot == EquipmentSlot.HEAD;
            armor.body.visible = slot == EquipmentSlot.CHEST || legs;
            armor.rightArm.visible = armor.leftArm.visible = slot == EquipmentSlot.CHEST;
            armor.rightLeg.visible = armor.leftLeg.visible = legs || slot == EquipmentSlot.FEET;
            // même type de rendu que l'armure : même profondeur, les pixels lumineux la recouvrent exactement
            armor.renderToBuffer(pose, buffers.getBuffer(RenderType.armorCutoutNoCull(legs ? GLOW_INNER : GLOW_OUTER)),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        }
    }
}
