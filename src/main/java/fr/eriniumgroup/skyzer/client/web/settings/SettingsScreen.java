package fr.eriniumgroup.skyzer.client.web.settings;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.client.web.WebPageHost;
import fr.eriniumgroup.skyzer.client.web.WebScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;
import java.util.Optional;

/** Écran des réglages client : page {@code settings}, sans serveur. Chaque changement est validé ici puis enregistré. */
public final class SettingsScreen extends WebScreen {

    @Nullable
    private final Screen parent;

    public SettingsScreen(@Nullable Screen parent) {
        super("settings", new JsonObject(), null);
        this.parent = parent;
        host().local(true);
        host().state(state());
    }

    private static JsonObject state() {
        JsonArray list = new JsonArray();
        for (ClientSetting s : ClientSettings.all()) {
            JsonObject o = new JsonObject();
            o.addProperty("id", s.id());
            o.addProperty("kind", s.kind().name().toLowerCase(java.util.Locale.ROOT));
            o.addProperty("label", Component.translatable(s.labelKey()).getString());
            Object v = s.get().get(), d = s.def();
            if (s.kind() == ClientSetting.Kind.BOOL) {
                o.addProperty("value", (Boolean) v);
                o.addProperty("def", (Boolean) d);
            } else {
                o.addProperty("value", (Double) v);
                o.addProperty("def", (Double) d);
                o.addProperty("min", s.min());
                o.addProperty("max", s.max());
                o.addProperty("step", s.step());
            }
            list.add(o);
        }
        JsonObject root = new JsonObject();
        root.add("settings", list);
        return root;
    }

    @Override
    public void onPageMessage(String action, JsonObject payload) {
        String id = payload.has("id") && payload.get("id").isJsonPrimitive() ? payload.get("id").getAsString() : "";
        ClientSetting s = ClientSettings.all().stream().filter(x -> x.id().equals(id)).findFirst().orElse(null);
        if (s == null) {
            return;
        }
        Optional<Object> value;
        if (action.equals("settings.set")) {
            value = SettingValue.parse(s.kind(), s.min(), s.max(), s.step(), payload.get("value"));
        } else if (action.equals("settings.reset")) {
            value = Optional.of(s.def());
        } else {
            return;
        }
        if (value.isPresent()) {
            s.set().accept(value.get());
        }
        host().state(state()); // une valeur refusée renvoie l'état réel : la page se recale
        if (value.isPresent() && s.id().equals("web.scale")) {
            host().resize(minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight(), pageScale());
        }
    }

    @Override
    protected double pageScale() {
        return WebPageHost.pageScale();
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }
}
