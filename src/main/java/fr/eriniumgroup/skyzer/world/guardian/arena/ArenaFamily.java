package fr.eriniumgroup.skyzer.world.guardian.arena;

import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import net.minecraft.util.StringRepresentable;

/** Famille d'une arène (propriété {@code family} du cœur), liée à un Ordre. */
public enum ArenaFamily implements StringRepresentable {
    SEVE(SkyzerOrder.SEVE), ENGRENAGE(SkyzerOrder.ENGRENAGE), ETOILES(SkyzerOrder.ETOILES);

    private final SkyzerOrder order;

    ArenaFamily(SkyzerOrder order) {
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
