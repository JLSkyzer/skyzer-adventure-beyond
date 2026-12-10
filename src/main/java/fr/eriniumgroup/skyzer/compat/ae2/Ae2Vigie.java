package fr.eriniumgroup.skyzer.compat.ae2;

import fr.eriniumgroup.skyzer.vigie.VigieBlockEntity;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** Branchement AE2 de la Vigie. Chargé seulement si AE2 est présent (seule classe nommée hors de ce paquet). */
public final class Ae2Vigie {

    private Ae2Vigie() {}

    public static void init(IEventBus modBus) {
        VigieBlockEntity.linkFactory = Ae2GridLink::new;
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(Ae2VigieGameTests.class));
    }
}
