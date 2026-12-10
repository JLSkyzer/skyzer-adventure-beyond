package fr.eriniumgroup.skyzer.contracts.block;

import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import net.minecraft.util.StringRepresentable;

/** L'Ordre d'une plaque ; les noms suivent {@link SkyzerOrder#id()} (repères du spawn). */
public enum PlaqueOrder implements StringRepresentable {
    SEVE(SkyzerOrder.SEVE), ENGRENAGE(SkyzerOrder.ENGRENAGE), ETOILES(SkyzerOrder.ETOILES);

    private final SkyzerOrder order;

    PlaqueOrder(SkyzerOrder order) {
        this.order = order;
    }

    public SkyzerOrder order() {
        return order;
    }

    @Override
    public String getSerializedName() {
        return order.id();
    }
}
