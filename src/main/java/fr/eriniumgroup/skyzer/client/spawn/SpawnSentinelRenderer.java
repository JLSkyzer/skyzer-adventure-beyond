package fr.eriniumgroup.skyzer.client.spawn;

import fr.eriniumgroup.skyzer.spawn.entity.SpawnSentinel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Rendu de la Sentinelle. */
public final class SpawnSentinelRenderer extends GeoEntityRenderer<SpawnSentinel> {

    public SpawnSentinelRenderer(EntityRendererProvider.Context context) {
        super(context, new SpawnSentinelModel());
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}
