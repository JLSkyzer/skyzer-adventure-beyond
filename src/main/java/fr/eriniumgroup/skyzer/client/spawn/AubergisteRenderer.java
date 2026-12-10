package fr.eriniumgroup.skyzer.client.spawn;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.spawn.tavern.Aubergiste;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Rendu de l'Aubergiste : {@code geo/entity/aubergiste.geo.json}, la tête suit le client (aucune zone lumineuse). */
public final class AubergisteRenderer extends GeoEntityRenderer<Aubergiste> {
    public AubergisteRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(SkyzerBeyond.id("aubergiste"), true));
    }
}
