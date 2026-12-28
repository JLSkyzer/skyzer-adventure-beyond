package fr.eriniumgroup.skyzer.compat.oc2r;

import fr.eriniumgroup.skyzer.warehouse.panel.PanelBlockEntity;
import li.cil.oc2.api.bus.device.Device;
import li.cil.oc2.api.bus.device.object.ObjectDevice;
import li.cil.oc2.api.bus.device.provider.BlockDeviceProvider;
import li.cil.oc2.api.bus.device.provider.BlockDeviceQuery;
import li.cil.oc2.api.util.Invalidatable;

/** Présente un Panneau de l'Entrepôt à un ordinateur relié par câble. */
public final class WarehouseDeviceProvider implements BlockDeviceProvider {

    @Override
    public Invalidatable<Device> getDevice(BlockDeviceQuery query) {
        if (query.getLevel().getBlockEntity(query.getQueryPosition()) instanceof PanelBlockEntity p) {
            return Invalidatable.of(new ObjectDevice(new WarehousePeripheral(p), "skyzer_warehouse"));
        }
        return Invalidatable.empty();
    }
}
