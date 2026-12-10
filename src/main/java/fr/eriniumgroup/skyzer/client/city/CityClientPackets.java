package fr.eriniumgroup.skyzer.client.city;

import fr.eriniumgroup.skyzer.client.toast.SkyzerToast;
import fr.eriniumgroup.skyzer.space.city.CityNetwork;

/** Réception des paquets de la Cité. */
public final class CityClientPackets {

    private CityClientPackets() {}

    public static void toast(CityNetwork.S2CToast m) {
        SkyzerToast.show(SkyzerToast.Kind.QUEST, m.title(), m.subtitle(), m.icon());
    }

    public static void storm(CityNetwork.S2CStorm m) {
        StormFog.set(m.running(), m.fogDistance());
    }
}
