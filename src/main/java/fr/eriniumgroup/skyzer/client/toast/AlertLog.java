package fr.eriniumgroup.skyzer.client.toast;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.web.WebJson;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.Deque;

/** Les vingt dernières bulles de la partie, montrées ou non : l'écran « Alertes » les liste. */
public final class AlertLog {

    private static final int MAX = 20;

    private record Alert(Component title, Component text, ItemStack icon, long at) {}

    private static final Deque<Alert> ALERTS = new ArrayDeque<>();

    private AlertLog() {}

    static void add(Component title, Component text, ItemStack icon) {
        ALERTS.addFirst(new Alert(title, text, icon.copy(), System.currentTimeMillis()));
        while (ALERTS.size() > MAX) {
            ALERTS.removeLast();
        }
    }

    public static void forget() {
        ALERTS.clear();
    }

    public static JsonObject state() {
        JsonArray list = new JsonArray();
        for (Alert a : ALERTS) {
            JsonObject o = new JsonObject();
            o.addProperty("at", a.at());
            o.add("title", WebJson.text(a.title()));
            o.add("text", WebJson.text(a.text()));
            if (!a.icon().isEmpty()) {
                o.add("item", WebJson.item(a.icon()));
            }
            list.add(o);
        }
        JsonObject s = new JsonObject();
        s.add("alerts", list);
        return s;
    }
}
