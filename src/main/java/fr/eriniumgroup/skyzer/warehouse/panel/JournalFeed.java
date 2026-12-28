package fr.eriniumgroup.skyzer.warehouse.panel;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;

import java.util.Comparator;
import java.util.List;
import java.util.OptionalLong;

/** Le journal d'un Panneau, tel que sa page le montre. */
final class JournalFeed {

    private static final int LINES = 60, SHOWN = 5;
    /** Au-delà, un stock qui baisse n'est pas une alerte. */
    private static final long SOON = 3 * Flow.DAY;

    private JournalFeed() {}

    private record Short(ItemKey key, long left) {}

    static JsonObject json(PanelBlockEntity panel, WarehouseNet net) {
        long now = System.currentTimeMillis();
        JsonObject o = new JsonObject();
        JsonArray soon = new JsonArray(), more = new JsonArray(), lines = new JsonArray();
        Flow<ItemKey> flow = panel.flow();
        List<Short> low = flow.keys().stream().toList().stream().map(k -> {
            OptionalLong left = flow.left(k, net.stock().getOrDefault(k, 0L), now);
            return left.isPresent() && left.getAsLong() < SOON ? new Short(k, left.getAsLong()) : null;
        }).filter(java.util.Objects::nonNull).sorted(Comparator.comparingLong(Short::left)).limit(SHOWN).toList();
        for (Short s : low) {
            JsonObject x = item(s.key);
            x.addProperty("minutes", s.left / 60_000);
            soon.add(x);
        }
        flow.keys().stream().filter(k -> flow.in(k) > flow.out(k)).sorted(Comparator.comparingLong(k -> flow.out(k) - flow.in(k))).limit(SHOWN).forEach(k -> {
            JsonObject x = item(k);
            x.addProperty("n", flow.in(k) - flow.out(k));
            more.add(x);
        });
        panel.history().lines().stream().limit(LINES).forEach(l -> {
            JsonObject x = item(l.key());
            x.addProperty("n", l.count());
            x.addProperty("who", l.who());
            x.addProperty("act", l.act().id());
            x.addProperty("at", l.at());
            lines.add(x);
        });
        o.add("soon", soon);
        o.add("more", more);
        o.add("lines", lines);
        return o;
    }

    private static JsonObject item(ItemKey k) {
        JsonObject x = new JsonObject();
        x.add("item", StockFeed.item(k));
        if (DropItem.is(k)) {
            x.addProperty("mb", true);
        }
        return x;
    }
}
