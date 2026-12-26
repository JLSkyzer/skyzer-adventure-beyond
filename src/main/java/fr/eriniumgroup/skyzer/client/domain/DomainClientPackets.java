package fr.eriniumgroup.skyzer.client.domain;

import fr.eriniumgroup.skyzer.client.compat.xaero.XaeroRefresh;
import fr.eriniumgroup.skyzer.domain.net.DomainNetwork;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;

/** Réception des paquets des Domaines. */
public final class DomainClientPackets {

    private DomainClientPackets() {}

    public static void areas(DomainNetwork.S2CAreas m) {
        ClientDomains.set(m.dim(), m.areas());
        XaeroRefresh.run(ResourceKey.create(Registries.DIMENSION, m.dim()));
    }

    public static void preview(DomainNetwork.S2CPreview m) {
        DomainBorders.preview(m);
    }

    public static void toggleBorders() {
        DomainBorders.toggle();
    }
}
