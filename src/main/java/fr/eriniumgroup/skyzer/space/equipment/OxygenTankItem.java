package fr.eriniumgroup.skyzer.space.equipment;

import earth.terrarium.adastra.common.items.GasTankItem;
import earth.terrarium.botarium.common.fluid.FluidConstants;

/** Réservoir de 2 000 mB : même classe que ceux d'Ad Astra, donc rempli par son chargeur d'oxygène. */
public class OxygenTankItem extends GasTankItem {

    public OxygenTankItem(Properties properties) {
        super(properties, FluidConstants.fromMillibuckets(2000), FluidConstants.fromMillibuckets(10));
    }
}
