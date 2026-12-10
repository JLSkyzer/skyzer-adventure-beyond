package fr.eriniumgroup.skyzer.compat.oc2r;

import fr.eriniumgroup.skyzer.messenger.terminal.AbstractTerminalBlockEntity;
import li.cil.oc2.api.bus.device.Device;
import li.cil.oc2.api.bus.device.object.ObjectDevice;
import li.cil.oc2.api.bus.device.provider.BlockDeviceProvider;
import li.cil.oc2.api.bus.device.provider.BlockDeviceQuery;
import li.cil.oc2.api.util.Invalidatable;

/** Présente un terminal à un ordinateur relié par câble. */
public final class TerminalDeviceProvider implements BlockDeviceProvider {

    @Override
    public Invalidatable<Device> getDevice(BlockDeviceQuery query) {
        if (query.getLevel().getBlockEntity(query.getQueryPosition()) instanceof AbstractTerminalBlockEntity t) {
            return Invalidatable.of(new ObjectDevice(new TerminalPeripheral(t), "skyzer_terminal"));
        }
        return Invalidatable.empty();
    }
}
