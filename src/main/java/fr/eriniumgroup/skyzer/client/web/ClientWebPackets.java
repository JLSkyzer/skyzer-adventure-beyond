package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.web.WebClientSink;
import fr.eriniumgroup.skyzer.web.WebParts;
import fr.eriniumgroup.skyzer.web.WebProtocol;
import fr.eriniumgroup.skyzer.web.WebScreens;
import fr.eriniumgroup.skyzer.web.packet.S2CWebOpen;
import fr.eriniumgroup.skyzer.web.packet.S2CWebPart;
import fr.eriniumgroup.skyzer.web.packet.S2CWebPatch;
import fr.eriniumgroup.skyzer.web.packet.S2CWebState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Optional;

/** Réception client des paquets web : ouvre l'écran, lui passe l'état et les différences. */
public final class ClientWebPackets implements WebClientSink {

    private static final Logger LOG = LogManager.getLogger("skyzer-web");

    private final WebParts parts = new WebParts();

    /** Lit un état, recollé s'il est venu en morceaux. */
    private Optional<JsonObject> parse(String screen, String last) {
        Optional<JsonObject> o = parts.join(last).flatMap(json -> WebProtocol.parseObject(json, WebProtocol.MAX_JOINED_CHARS));
        if (o.isEmpty()) {
            LOG.warn("[web] state of {} refused (invalid or too long JSON)", screen);
        }
        return o;
    }

    @Override
    public void part(S2CWebPart m) {
        parts.add(m.first(), m.text());
    }

    @Override
    public void open(S2CWebOpen m) {
        if (!WebProtocol.validScreen(m.screen()) || !WebScreens.isDeclared(m.screen())) {
            parts.join("");
            LOG.warn("[web] refused to open an undeclared screen: {}", m.screen());
            return;
        }
        parse(m.screen(), m.json()).ifPresent(init -> {
            Minecraft mc = Minecraft.getInstance();
            if (m.screen().equals("webtest_unavailable")) {
                mc.setScreen(new WebUnavailableScreen(null, WebFailure.ABSENT, () -> LOG.info("webtest: disconnect requested")));
                return;
            }
            // Un écran hybride est déjà ouvert par le menu : il reçoit son état, on n'en ouvre pas un second.
            Optional<WebStateScreen> open = current(m.screen());
            if (open.isPresent()) {
                open.get().onState(init);
                return;
            }
            Screen screen = WebScreenRegistry.create(m.screen(), init, m.pos());
            if (mc.player != null && mc.player.containerMenu instanceof fr.eriniumgroup.skyzer.web.HybridMenu) {
                mc.player.containerMenu = mc.player.inventoryMenu; // déjà fermé côté serveur (WebNet.open)
            }
            mc.setScreen(screen);
        });
    }

    @Override
    public void state(S2CWebState m) {
        Optional<JsonObject> state = parse(m.screen(), m.json()); // même sans écran : les morceaux sont consommés
        current(m.screen()).ifPresent(s -> state.ifPresent(s::onState));
    }

    @Override
    public void patch(S2CWebPatch m) {
        Optional<JsonObject> patch = parse(m.screen(), m.json());
        current(m.screen()).ifPresent(s -> patch.ifPresent(s::onPatch));
    }

    @Override
    public void close(String screen) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof WebStateScreen s && s.screenId().equals(screen)) {
            mc.setScreen(null);
        }
    }

    @Override
    public void purse(String text) {
        WebPageHost.purse(text, Minecraft.getInstance().screen instanceof WebStateScreen s ? s.host() : null);
    }

    @Override
    public void refused(String screen, String why) {
        current(screen).ifPresent(s -> s.host().refused(why));
    }

    private static Optional<WebStateScreen> current(String screen) {
        if (Minecraft.getInstance().screen instanceof WebStateScreen s && s.screenId().equals(screen)) {
            return Optional.of(s);
        }
        return Optional.<WebStateScreen>ofNullable(WebCovered.current()).filter(s -> s.screenId().equals(screen));
    }
}
