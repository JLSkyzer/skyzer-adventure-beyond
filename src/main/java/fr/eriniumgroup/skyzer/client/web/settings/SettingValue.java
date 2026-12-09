package fr.eriniumgroup.skyzer.client.web.settings;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.Optional;

/** Validation pure d'une valeur de réglage reçue d'une page : jamais de décision côté page. */
public final class SettingValue {

    private SettingValue() {}

    public static Optional<Object> parse(ClientSetting.Kind kind, double min, double max, double step, JsonElement v) {
        if (!(v instanceof JsonPrimitive p)) {
            return Optional.empty();
        }
        if (kind == ClientSetting.Kind.BOOL) {
            return p.isBoolean() ? Optional.of(p.getAsBoolean()) : Optional.empty();
        }
        if (!p.isNumber()) {
            return Optional.empty();
        }
        double d = p.getAsDouble();
        if (Double.isNaN(d) || Double.isInfinite(d) || d < min || d > max) {
            return Optional.empty();
        }
        double snapped = step > 0 ? min + Math.round((d - min) / step) * step : d;
        snapped = Math.min(max, Math.max(min, snapped));
        return Optional.of(Math.round(snapped * 1e6) / 1e6);
    }
}
