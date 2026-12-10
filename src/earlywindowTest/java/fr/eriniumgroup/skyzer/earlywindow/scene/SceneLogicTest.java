package fr.eriniumgroup.skyzer.earlywindow.scene;

import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SceneLogicTest {

    private static SceneManifest.Anim anim(String type, double period, double phase, double min, double max,
                                           double amplitude, double[] from, double[] to, double duration) {
        return new SceneManifest.Anim(type, period, phase, min, max, amplitude, from, to, duration);
    }

    private static String manifest(String size, String type) {
        return "{\"version\":1," + size + "\"layers\":[{\"id\":\"a\",\"file\":\"a.png\",\"z\":0,\"anim\":{\"type\":\""
                + type + "\"}}],\"bar\":{\"y\":0.86,\"width\":0.46,\"height\":0.006},"
                + "\"quotes\":{\"y\":0.92,\"intervalMillis\":7000}}";
    }

    @Test
    void manifesteValideEtErreursNommees() {
        SceneManifest m = SceneManifest.parse(new StringReader(manifest("\"size\":[2560,1440],", "none")));
        assertEquals("a.png", m.layers().get(0).file());
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> SceneManifest.parse(new StringReader(manifest("", "none")))).getMessage().contains("size"));
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> SceneManifest.parse(new StringReader(manifest("\"size\":[2560,1440],", "zoom"))))
                .getMessage().contains("anim.type"));
    }

    @Test
    void cheminDansUnNomDeFichierRefuse() {
        String json = manifest("\"size\":[2560,1440],", "none").replace("a.png", "../a.png");
        assertThrows(IllegalArgumentException.class, () -> SceneManifest.parse(new StringReader(json)));
    }

    @Test
    void scintillement() {
        SceneManifest.Anim a = anim("twinkle", 4, 0, 0.45, 1.0, 0, null, null, 0);
        assertEquals(0.725, LayerAnimator.at(a, 0, 1920, 1080, true).alpha(), 1e-9);
        assertEquals(1.0, LayerAnimator.at(a, 1000, 1920, 1080, true).alpha(), 1e-9);
        assertEquals(0.45, LayerAnimator.at(a, 3000, 1920, 1080, true).alpha(), 1e-9);
        assertEquals(0.725, LayerAnimator.at(a, 3000, 1920, 1080, false).alpha(), 1e-9);
    }

    @Test
    void etoileFilante() {
        SceneManifest.Anim a = anim("shooting_star", 14, 0, 0, 0, 0, new double[] {0.62, 0.06},
                new double[] {0.40, 0.20}, 1.2);
        LayerAnimator.LayerState mid = LayerAnimator.at(a, 600, 1920, 1080, true);
        assertTrue(mid.visible());
        assertEquals(979.2, mid.offsetX(), 1e-6);
        assertEquals(140.4, mid.offsetY(), 1e-6);
        assertEquals(1.0, mid.alpha(), 1e-9);
        assertFalse(LayerAnimator.at(a, 5000, 1920, 1080, true).visible());
        assertFalse(LayerAnimator.at(a, 600, 1920, 1080, false).visible());
    }

    @Test
    void derive() {
        SceneManifest.Anim a = anim("drift", 50, 0, 0, 0, 16, null, null, 0);
        assertEquals(16, LayerAnimator.at(a, 12_500, 2560, 1440, true).offsetX(), 1e-6);
        assertEquals(8, LayerAnimator.at(a, 12_500, 1280, 720, true).offsetX(), 1e-6);
    }

    @Test
    void degrade() {
        assertEquals(0xFFA855F7, GradientBar.argbAt(0));
        assertEquals(0xFF7089F8, GradientBar.argbAt(0.25));
        assertEquals(0xFF38BDF8, GradientBar.argbAt(0.5));
        assertEquals(0xFFFB923C, GradientBar.argbAt(2));
    }

    @Test
    void citations() {
        assertEquals(0, QuoteRotator.index(0, 7000, 8));
        assertEquals(1, QuoteRotator.index(7000, 7000, 8));
        assertEquals(0, QuoteRotator.index(56_000, 7000, 8));
        assertEquals(0, QuoteRotator.alpha(7000, 7000), 1e-9);
        assertEquals(1, QuoteRotator.alpha(3500, 7000), 1e-9);
    }

    private static ProgressReader.Snapshot meter(String name, String label, int current, int steps) {
        return new ProgressReader.Snapshot(name, label, current, steps);
    }

    @Test
    void progressionMonotoneEtPhases() {
        ProgressReader p = new ProgressReader();
        p.update(List.of(), List.of(), 0);
        assertEquals(ProgressReader.Phase.START, p.phase());
        p.update(List.of(meter("Mod Gather", "create", 77, 154)), List.of("Forge loading 47.4.20"), 100);
        assertEquals(ProgressReader.Phase.MODS, p.phase());
        assertEquals(0.30, p.fraction(), 1e-9);
        assertEquals("Mods 77/154 : create", p.detail());
        p.update(List.of(meter("Mod Gather", "create", 10, 154)), List.of(), 200);
        assertEquals(0.30, p.fraction(), 1e-9);
        p.update(List.of(meter("State transition x", "", 1, 2)), List.of(), 300);
        assertEquals(ProgressReader.Phase.REGISTRIES, p.phase());
        assertEquals(0.625, p.fraction(), 1e-9);
        p.update(List.of(meter("Mod Gather", "create", 1, 154)), List.of(), 400);
        assertEquals(ProgressReader.Phase.REGISTRIES, p.phase());
        p.resources(0.5f);
        assertEquals(ProgressReader.Phase.RESOURCES, p.phase());
        assertEquals(0.85, p.fraction(), 1e-6);
        assertEquals("", p.detail());
    }

    @Test
    void jaugeDeMinecraftDisparueTermine() {
        ProgressReader p = new ProgressReader();
        p.update(List.of(meter("Minecraft Progress", "", 3, 10)), List.of(), 0);
        p.update(List.of(), List.of(), 10);
        assertEquals(ProgressReader.Phase.DONE, p.phase());
        assertEquals(1, p.fraction(), 1e-9);
    }
}
