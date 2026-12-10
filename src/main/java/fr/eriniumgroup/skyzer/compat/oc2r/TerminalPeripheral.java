package fr.eriniumgroup.skyzer.compat.oc2r;

import fr.eriniumgroup.skyzer.messenger.auto.TerminalApi;
import fr.eriniumgroup.skyzer.messenger.terminal.AbstractTerminalBlockEntity;
import li.cil.oc2.api.bus.device.object.Callback;
import li.cil.oc2.api.bus.device.object.Parameter;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Méthodes visibles de l'ordinateur (exécutées sur le fil serveur) ; toutes les règles sont dans {@link TerminalApi}. */
public final class TerminalPeripheral {

    private final AbstractTerminalBlockEntity terminal;

    TerminalPeripheral(AbstractTerminalBlockEntity terminal) {
        this.terminal = terminal;
    }

    @Callback
    public List<Map<String, Object>> getCatalog() {
        return TerminalApi.catalog(terminal);
    }

    @Callback
    public long getBalance() {
        return TerminalApi.balance(terminal);
    }

    @Callback
    public Map<String, Object> buy(@Parameter("item") String item, @Parameter("count") int count) {
        return TerminalApi.buy(terminal, item, count);
    }

    @Callback
    public Map<String, Object> sell() {
        return TerminalApi.sell(terminal);
    }

    @Callback
    public List<Map<String, Object>> getDroneStatus() {
        return TerminalApi.droneStatus(terminal);
    }

    @Callback
    public List<Map<String, Object>> getQueue() {
        return TerminalApi.queue(terminal);
    }

    // OC2R compare les périphériques pour ne pas les recréer à chaque rafraîchissement du bus.
    @Override
    public boolean equals(Object o) {
        return o instanceof TerminalPeripheral p && p.terminal == terminal;
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(terminal);
    }
}
