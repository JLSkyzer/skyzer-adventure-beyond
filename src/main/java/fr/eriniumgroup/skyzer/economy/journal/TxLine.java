package fr.eriniumgroup.skyzer.economy.journal;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.economy.TxType;

import javax.annotation.Nullable;
import java.time.Instant;
import java.util.UUID;

/** Une ligne JSON (sur une seule ligne) par variation de solde. */
public final class TxLine {

    private static final Gson GSON = new Gson();

    public record Party(UUID uuid, String name, long balanceAfter) {}

    private TxLine() {}

    private static JsonObject party(Party p) {
        JsonObject o = new JsonObject();
        o.addProperty("uuid", p.uuid().toString());
        o.addProperty("name", p.name());
        o.addProperty("after", p.balanceAfter());
        return o;
    }

    public static String format(Instant t, TxType type, @Nullable Party from, @Nullable Party to, long cents, String ref) {
        JsonObject o = new JsonObject();
        o.addProperty("t", t.toString());
        o.addProperty("type", type.name());
        if (from != null) {
            o.add("from", party(from));
        }
        if (to != null) {
            o.add("to", party(to));
        }
        o.addProperty("cents", cents);
        o.addProperty("ref", ref);
        return GSON.toJson(o);
    }

    public static String marker(Instant t, String event) {
        JsonObject o = new JsonObject();
        o.addProperty("t", t.toString());
        o.addProperty("event", event);
        return GSON.toJson(o);
    }
}
