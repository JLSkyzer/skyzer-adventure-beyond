package fr.eriniumgroup.skyzer.compat.oc2r;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import li.cil.oc2.api.bus.device.provider.BlockDeviceProvider;
import li.cil.oc2.api.util.Registries;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;

/**
 * Périphérique OC2R des terminaux. Chargé seulement si OC2R est présent (seule classe nommée hors de ce paquet).
 * Le bus de périphériques est local : il ne dépend pas du réseau natif d'OC2R ({@code oc2rnet.dll}, Windows seulement).
 */
public final class Oc2rCompat {

    private static final DeferredRegister<BlockDeviceProvider> PROVIDERS =
            DeferredRegister.create(Registries.BLOCK_DEVICE_PROVIDER, SkyzerBeyond.MOD_ID);

    private Oc2rCompat() {}

    public static void init(IEventBus modBus) {
        PROVIDERS.register("terminal", TerminalDeviceProvider::new);
        PROVIDERS.register("warehouse", WarehouseDeviceProvider::new);
        PROVIDERS.register(modBus);
    }
}
