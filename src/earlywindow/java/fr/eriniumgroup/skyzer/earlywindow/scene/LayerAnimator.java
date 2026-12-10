package fr.eriniumgroup.skyzer.earlywindow.scene;

/**
 * Mathématiques d'animation, pures. Recopiées à l'identique dans
 * {@code assets/skyzer_beyond/html/title/scene.js} (fonction {@code at}) : modifier les deux.
 */
public final class LayerAnimator {

    /**
     * Pour {@code shooting_star}, les décalages sont la position absolue du centre en pixels d'écran et la rotation
     * est le cap du trajet ; pour {@code drift}, {@code offsetX} est un décalage.
     */
    public record LayerState(double alpha, double offsetX, double offsetY, double rotationDeg, boolean visible) {}

    private static final LayerState STILL = new LayerState(1, 0, 0, 0, true);
    private static final LayerState HIDDEN = new LayerState(0, 0, 0, 0, false);

    private LayerAnimator() {}

    public static LayerState at(SceneManifest.Anim a, long tMillis, int screenW, int screenH, boolean animations) {
        double t = (animations ? tMillis : 0) / 1000.0;
        switch (a.type()) {
            case "twinkle", "pulse" -> {
                double wave = 0.5 + 0.5 * Math.sin(2 * Math.PI * (t / a.period() + a.phase()));
                return new LayerState(a.min() + (a.max() - a.min()) * wave, 0, 0, 0, true);
            }
            case "rotate" -> {
                return new LayerState(1, 0, 0, (360 * (t / a.period())) % 360, true);
            }
            case "drift" -> {
                double x = a.amplitude() * (screenW / 2560.0) * Math.sin(2 * Math.PI * t / a.period());
                return new LayerState(1, x, 0, 0, true);
            }
            case "shooting_star" -> {
                double u = (t % a.period()) / a.duration();
                if (!animations || u < 0 || u > 1) {
                    return HIDDEN;
                }
                double dx = (a.to()[0] - a.from()[0]) * screenW;
                double dy = (a.to()[1] - a.from()[1]) * screenH;
                return new LayerState(Math.sin(Math.PI * u), a.from()[0] * screenW + dx * u,
                        a.from()[1] * screenH + dy * u, Math.toDegrees(Math.atan2(dy, dx)), true);
            }
            default -> {
                return STILL;
            }
        }
    }
}
