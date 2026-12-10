package fr.eriniumgroup.skyzer.client.codex;

import fr.eriniumgroup.skyzer.codex.daily.AutelRecompensesBlockEntity;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

public final class AutelRenderer extends GeoBlockRenderer<AutelRecompensesBlockEntity> {

    public AutelRenderer() {
        super(new AutelModel());
    }
}
