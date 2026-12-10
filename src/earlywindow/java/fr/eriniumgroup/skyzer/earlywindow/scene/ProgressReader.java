package fr.eriniumgroup.skyzer.earlywindow.scene;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Progression du chargement déduite des jauges et messages de FML : jamais décroissante, phases jamais en arrière.
 * Pur : l'appelant convertit les objets de {@code StartupNotificationManager}.
 */
public final class ProgressReader {

    public enum Phase { START, MODS, REGISTRIES, RESOURCES, DONE }

    public record Snapshot(String name, String label, int current, int steps) {}

    /** Début de chaque phase sur la barre, puis la fin. */
    private static final double[] PARTS = {0, 0.05, 0.55, 0.70, 1.0};
    private static final double TIME_CAP = 0.9;
    private static final double TIME_CONSTANT_MILLIS = 20_000;
    private static final Pattern MOD_ID = Pattern.compile("[a-z][a-z0-9_]{1,63}");

    private Phase phase = Phase.START;
    private double fraction;
    private String detail = "";
    private long phaseStart = -1;
    private boolean sawResourcesMeter;

    public void update(List<Snapshot> meters, List<String> messages, long nowMillis) {
        Snapshot mods = null;
        Snapshot registries = null;
        Snapshot resources = null;
        Phase seen = Phase.START;
        for (String m : messages) {
            if (m.startsWith("Forge loading")) {
                seen = max(seen, Phase.MODS);
            } else if (m.startsWith("REGISTERING")) {
                seen = max(seen, Phase.REGISTRIES);
            }
        }
        for (Snapshot s : meters) {
            if (s.name().equals("Mod Gather") || (s.name().equals("EARLY") && s.label().startsWith("Loading mods"))) {
                seen = max(seen, Phase.MODS);
                if (s.steps() > 0) {
                    mods = s;
                }
            } else if (s.name().startsWith("State transition")) {
                seen = max(seen, Phase.REGISTRIES);
                registries = s;
            } else if (s.name().equals("Minecraft Progress")) {
                seen = max(seen, Phase.RESOURCES);
                resources = s;
                sawResourcesMeter = true;
            }
        }
        if (sawResourcesMeter && resources == null) {
            seen = Phase.DONE;
        }
        enter(max(phase, seen), nowMillis);
        if (mods != null && phase == Phase.MODS) {
            String name = MOD_ID.matcher(mods.label()).matches() ? " : " + mods.label() : "";
            detail = "Mods " + mods.current() + "/" + mods.steps() + name;
        } else if (phase != Phase.MODS) {
            detail = "";
        }
        if (phase == Phase.DONE) {
            fraction = 1;
            return;
        }
        Snapshot meter = switch (phase) {
            case MODS -> mods;
            case REGISTRIES -> registries;
            case RESOURCES -> resources;
            default -> null;
        };
        double inside;
        if (meter != null && meter.steps() > 0) {
            inside = meter.current() / (double) meter.steps();
        } else {
            inside = TIME_CAP * (1 - Math.exp(-Math.max(0, nowMillis - phaseStart) / TIME_CONSTANT_MILLIS));
        }
        raise(phase, inside);
    }

    /** Avancement du rechargement des ressources, donné par le mod une fois dans le jeu. */
    public void resources(float p) {
        if (phase != Phase.DONE) {
            phase = Phase.RESOURCES;
            detail = "";
            raise(Phase.RESOURCES, p);
        }
    }

    private void raise(Phase of, double inside) {
        int i = of.ordinal();
        double p = Math.max(0, Math.min(1, inside));
        fraction = Math.max(fraction, PARTS[i] + (PARTS[i + 1] - PARTS[i]) * p);
    }

    private void enter(Phase next, long now) {
        if (next != phase || phaseStart < 0) {
            phase = next;
            phaseStart = now;
        }
    }

    private static Phase max(Phase a, Phase b) {
        return a.ordinal() >= b.ordinal() ? a : b;
    }

    public double fraction() {
        return fraction;
    }

    public Phase phase() {
        return phase;
    }

    public String detail() {
        return detail;
    }
}
