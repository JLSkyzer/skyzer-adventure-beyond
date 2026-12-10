package fr.eriniumgroup.skyzer.client.codex;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.codex.daily.AutelRecompensesBlockEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedBlockGeoModel;

/** Modèle provisoire (en attente de validation) : géométrie du mod, texture vanilla d'améthyste. */
public final class AutelModel extends DefaultedBlockGeoModel<AutelRecompensesBlockEntity> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("minecraft", "textures/block/amethyst_block.png");

    public AutelModel() {
        super(new ResourceLocation(SkyzerBeyond.MOD_ID, "autel_recompenses"));
    }

    @Override
    public ResourceLocation getTextureResource(AutelRecompensesBlockEntity animatable) {
        return TEXTURE;
    }
}
