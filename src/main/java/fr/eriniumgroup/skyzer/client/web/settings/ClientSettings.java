package fr.eriniumgroup.skyzer.client.web.settings;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Registre des réglages client ; tout système y inscrit ses options, l'écran {@code settings} les liste. */
public final class ClientSettings {

    private static final Pattern ID = Pattern.compile("[a-z0-9_.]{1,48}");
    private static final List<ClientSetting> ALL = new ArrayList<>();

    private ClientSettings() {}

    private static synchronized void add(ClientSetting s) {
        if (!ID.matcher(s.id()).matches()) {
            throw new IllegalArgumentException("identifiant de réglage invalide : " + s.id());
        }
        if (ALL.stream().anyMatch(x -> x.id().equals(s.id()))) {
            throw new IllegalStateException("réglage déjà inscrit : " + s.id());
        }
        ALL.add(s);
    }

    public static void register(String id, ForgeConfigSpec.BooleanValue value, String labelKey) {
        add(new ClientSetting(id, ClientSetting.Kind.BOOL, labelKey, 0, 1, 0,
                value::get, v -> { value.set((Boolean) v); value.save(); }, value.getDefault()));
    }

    public static void register(String id, ForgeConfigSpec.DoubleValue value, double min, double max, double step, String labelKey) {
        add(new ClientSetting(id, ClientSetting.Kind.DOUBLE, labelKey, min, max, step,
                value::get, v -> { value.set((Double) v); value.save(); }, value.getDefault()));
    }

    public static synchronized List<ClientSetting> all() {
        return List.copyOf(ALL);
    }

    /** Pour les tests. */
    static synchronized void clearForTests() {
        ALL.clear();
    }
}
