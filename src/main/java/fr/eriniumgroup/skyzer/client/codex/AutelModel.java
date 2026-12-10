package fr.eriniumgroup.skyzer.client.codex;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.codex.daily.AutelRecompensesBlockEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedBlockGeoModel;

/** Géométrie, texture 64 x 64 et animations de l'Autel des récompenses (chemins par défaut de GeckoLib). */
public final class AutelModel extends DefaultedBlockGeoModel<AutelRecompensesBlockEntity> {

    public AutelModel() {
        super(new ResourceLocation(SkyzerBeyond.MOD_ID, "autel_recompenses"));
    }
}
