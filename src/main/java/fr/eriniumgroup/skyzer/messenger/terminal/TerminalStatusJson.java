package fr.eriniumgroup.skyzer.messenger.terminal;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.messenger.flight.FlightStatus;
import fr.eriniumgroup.skyzer.web.WebJson;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;
import java.util.UUID;

/** Statut des Messagers d'un terminal pour la page : positions arrondies (jamais exactes), cargaisons en {@code $item}. */
public final class TerminalStatusJson {

    private TerminalStatusJson() {}

    public static JsonObject build(MinecraftServer server, UUID terminalId) {
        MessengerService svc = MessengerService.get(server);
        long now = server.overworld().getGameTime();
        JsonArray flights = new JsonArray();
        for (FlightStatus f : svc.statusOf(terminalId, now)) {
            JsonObject o = new JsonObject();
            o.addProperty("id", f.flightId().toString());
            o.addProperty("kind", f.kind().name().toLowerCase(Locale.ROOT));
            o.addProperty("phase", f.phase().name().toLowerCase(Locale.ROOT));
            o.addProperty("order", f.orderId());
            o.addProperty("progress", f.progressPermille());
            o.addProperty("seconds", Math.max(0, (f.remainingTicks() + 19) / 20));
            o.addProperty("where", f.approxPos());
            o.addProperty("dim", f.dimension());
            JsonArray cargo = new JsonArray();
            for (ItemStack s : f.cargo()) {
                cargo.add(WebJson.item(s));
            }
            o.add("cargo", cargo);
            flights.add(o);
        }
        JsonObject st = new JsonObject();
        st.add("flights", flights);
        st.addProperty("queue", svc.queueSize(terminalId));
        st.addProperty("free", svc.freeMessengers(terminalId));
        st.addProperty("fee", svc.quoteFee(terminalId));
        return st;
    }
}
