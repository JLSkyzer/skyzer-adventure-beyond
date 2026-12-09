package fr.eriniumgroup.skyzer.web.demo;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebNet;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Actions de la page de démonstration : le serveur valide tout, la page ne décide rien. */
public final class WebTestActions {

    private static final Logger LOG = LogManager.getLogger("skyzer_beyond");
    public static final int MAX_ECHO = 256;

    private WebTestActions() {}

    public static void register() {
        String s = WebTestContent.SCREEN;
        WebActionRouter.register(s, "ping", (p, payload) -> {
            JsonObject patch = new JsonObject();
            patch.addProperty("counter", WebTestContent.increment(p.getUUID()));
            WebNet.patch(p, s, patch);
        });
        WebActionRouter.register(s, "echo", (p, payload) -> {
            String text = payload.has("text") && payload.get("text").isJsonPrimitive() ? payload.get("text").getAsString() : "";
            if (!Guard.shortString(text, MAX_ECHO)) {
                return; // vide, trop long ou avec caractère de contrôle : refusé, état inchangé
            }
            LOG.info("webtest echo: {}", text);
            WebTestContent.setEcho(p.getUUID(), text);
            JsonObject patch = new JsonObject();
            patch.addProperty("lastEcho", text);
            WebNet.patch(p, s, patch);
        });
        WebActionRouter.register(s, "selftest", (p, payload) -> LOG.info("webtest selftest: {}", payload));
        WebActionRouter.register(s, "pwned", (p, payload) -> LOG.error("webtest pwned: du code de page hostile s'est exécuté (ne doit jamais arriver)"));
    }
}
