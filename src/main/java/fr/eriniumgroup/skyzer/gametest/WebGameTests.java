package fr.eriniumgroup.skyzer.gametest;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebScreens;
import fr.eriniumgroup.skyzer.web.packet.C2SWebAction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/** Protocole page ↔ serveur : une action n'atteint son gestionnaire que si le joueur a ouvert l'écran (M0b, tâche 1). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WebGameTests {

    private static final AtomicInteger PROBES = new AtomicInteger();
    private static final AtomicReference<JsonObject> LAST = new AtomicReference<>();
    private static boolean registered;

    private WebGameTests() {}

    private static synchronized void ensureHandler() {
        if (!registered) {
            registered = true;
            WebActionRouter.register(WebScreens.WEBTEST, "probe", (p, payload) -> {
                PROBES.incrementAndGet();
                LAST.set(payload);
            });
        }
        PROBES.set(0);
        LAST.set(null);
    }

    private static C2SWebAction probe(String json) {
        return new C2SWebAction(WebScreens.WEBTEST, "probe", json);
    }

    @GameTest(template = "empty3x3x3")
    public static void actionDeLEcranOuvertAcceptee(GameTestHelper h) {
        ensureHandler();
        ServerPlayer p = TestPlayers.join(h, "WebOuvert");
        WebNet.open(p, WebScreens.WEBTEST, new JsonObject(), null);
        WebActionRouter.dispatch(p, probe("{\"n\":7}"));
        if (PROBES.get() != 1 || LAST.get() == null || LAST.get().get("n").getAsInt() != 7) {
            h.fail("l'action de l'écran ouvert n'a pas atteint le gestionnaire : " + PROBES.get());
        }
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void actionSansSessionRefusee(GameTestHelper h) {
        ensureHandler();
        ServerPlayer p = TestPlayers.join(h, "WebSansSession");
        WebActionRouter.dispatch(p, probe("{}"));
        if (PROBES.get() != 0) {
            h.fail("action acceptée sans écran ouvert");
        }
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void actionTropGrosseRefusee(GameTestHelper h) {
        ensureHandler();
        ServerPlayer p = TestPlayers.join(h, "WebGros");
        WebNet.open(p, WebScreens.WEBTEST, new JsonObject(), null);
        WebActionRouter.dispatch(p, probe("{\"a\":\"" + "x".repeat(40_000) + "\"}"));
        if (PROBES.get() != 0) {
            h.fail("action de 40 000 caractères acceptée");
        }
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void rafaleLimitee(GameTestHelper h) {
        ensureHandler();
        ServerPlayer p = TestPlayers.join(h, "WebRafale");
        WebNet.open(p, WebScreens.WEBTEST, new JsonObject(), null);
        for (int i = 0; i < 100; i++) {
            WebActionRouter.dispatch(p, probe("{}"));
        }
        if (PROBES.get() < 19 || PROBES.get() > 21) {
            h.fail("rafale de 100 actions : " + PROBES.get() + " acceptées au lieu de 20");
        }
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void kitCloseFermeLaSession(GameTestHelper h) {
        ensureHandler();
        ServerPlayer p = TestPlayers.join(h, "WebFerme");
        WebNet.open(p, WebScreens.WEBTEST, new JsonObject(), null);
        WebActionRouter.dispatch(p, new C2SWebAction(WebScreens.WEBTEST, WebActionRouter.KIT_CLOSE, "{}"));
        WebActionRouter.dispatch(p, probe("{}"));
        if (PROBES.get() != 0) {
            h.fail("action acceptée après kit:close");
        }
        TestPlayers.leave(p);
        h.succeed();
    }
}
