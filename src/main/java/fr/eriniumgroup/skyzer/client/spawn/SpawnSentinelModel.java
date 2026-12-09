package fr.eriniumgroup.skyzer.client.spawn;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.spawn.entity.SpawnSentinel;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/** Modèle de la Sentinelle : {@code geo/entity/sentinelle.geo.json}, la tête suit le joueur. */
public final class SpawnSentinelModel extends DefaultedEntityGeoModel<SpawnSentinel> {

    public SpawnSentinelModel() {
        super(SkyzerBeyond.id("sentinelle"), true);
    }
}
