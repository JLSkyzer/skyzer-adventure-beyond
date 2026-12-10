package fr.eriniumgroup.skyzer.client.codex;

import fr.eriniumgroup.skyzer.codex.daily.AutelRecompensesBlockEntity;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public final class AutelRenderer extends GeoBlockRenderer<AutelRecompensesBlockEntity> {

    public AutelRenderer() {
        super(new AutelModel());
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}
