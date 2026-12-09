package fr.eriniumgroup.skyzer.client.web.settings;

import java.util.function.Consumer;
import java.util.function.Supplier;

/** Un réglage client montré par l'écran de réglages. */
public record ClientSetting(String id, Kind kind, String labelKey, double min, double max, double step,
                            Supplier<Object> get, Consumer<Object> set, Object def) {

    public enum Kind { BOOL, DOUBLE }
}
