package fr.eriniumgroup.skyzer.compat.oc2r;

import fr.eriniumgroup.skyzer.warehouse.panel.ComputerApi;
import fr.eriniumgroup.skyzer.warehouse.panel.PanelBlockEntity;
import li.cil.oc2.api.bus.device.object.Callback;
import li.cil.oc2.api.bus.device.object.Parameter;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Méthodes d'un Panneau visibles de l'ordinateur (exécutées sur le fil serveur) ; les règles sont dans {@link ComputerApi}. */
public final class WarehousePeripheral {

    private final PanelBlockEntity panel;

    WarehousePeripheral(PanelBlockEntity panel) {
        this.panel = panel;
    }

    @Callback
    public List<Map<String, Object>> getStock() {
        return ComputerApi.stock(panel);
    }

    @Callback
    public List<Map<String, Object>> find(@Parameter("item") String item) {
        return ComputerApi.find(panel, item);
    }

    @Callback
    public Map<String, Object> craft(@Parameter("item") String item, @Parameter("count") int count) {
        return ComputerApi.craft(panel, item, count);
    }

    @Callback
    public List<Map<String, Object>> getPorters() {
        return ComputerApi.porters(panel);
    }

    @Callback
    public List<Map<String, Object>> getOrders() {
        return ComputerApi.orders(panel);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof WarehousePeripheral p && p.panel == panel;
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(panel);
    }
}
