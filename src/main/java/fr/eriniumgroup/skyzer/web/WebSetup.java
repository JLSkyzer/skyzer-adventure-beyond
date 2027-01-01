package fr.eriniumgroup.skyzer.web;

import fr.eriniumgroup.skyzer.core.network.PacketRegistrar;
import fr.eriniumgroup.skyzer.core.network.SkyzerNetwork;
import fr.eriniumgroup.skyzer.web.packet.C2SWebAction;
import fr.eriniumgroup.skyzer.web.packet.S2CWebClose;
import fr.eriniumgroup.skyzer.web.packet.S2CWebOpen;
import fr.eriniumgroup.skyzer.web.packet.S2CWebPart;
import fr.eriniumgroup.skyzer.web.packet.S2CWebPatch;
import fr.eriniumgroup.skyzer.web.packet.S2CWebPurse;
import fr.eriniumgroup.skyzer.web.packet.S2CWebRefused;
import fr.eriniumgroup.skyzer.web.packet.S2CWebState;
import fr.eriniumgroup.skyzer.core.config.SkyzerClientConfig;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.network.simple.SimpleChannel;

/** Branchement du socle web : canal « web », paquets, écrans de démonstration. */
public final class WebSetup {

    public static final SimpleChannel CHANNEL = SkyzerNetwork.channel("web", "2");
    public static final PacketRegistrar PACKETS = new PacketRegistrar(CHANNEL);

    private static volatile WebClientSink clientSink;

    private WebSetup() {}

    public static void init(IEventBus modBus) {
        PACKETS.toServer(C2SWebAction.class, C2SWebAction::encode, C2SWebAction::decode,
                (m, p) -> WebActionRouter.dispatch(p, m));
        PACKETS.toClient(S2CWebOpen.class, S2CWebOpen::encode, S2CWebOpen::decode, m -> sink().open(m));
        PACKETS.toClient(S2CWebState.class, S2CWebState::encode, S2CWebState::decode, m -> sink().state(m));
        PACKETS.toClient(S2CWebPatch.class, S2CWebPatch::encode, S2CWebPatch::decode, m -> sink().patch(m));
        PACKETS.toClient(S2CWebClose.class, S2CWebClose::encode, S2CWebClose::decode, m -> sink().close(m.screen()));
        PACKETS.toClient(S2CWebPurse.class, S2CWebPurse::encode, S2CWebPurse::decode, m -> sink().purse(m.text()));
        PACKETS.toClient(S2CWebPart.class, S2CWebPart::encode, S2CWebPart::decode, m -> sink().part(m));
        PACKETS.toClient(S2CWebRefused.class, S2CWebRefused::encode, S2CWebRefused::decode, m -> sink().refused(m.screen(), m.why()));
        WebScreens.declare("webtest");
        WebScreens.declare("webtest_hybrid");
        WebScreens.declare("webtest_unavailable");
        WebScreens.declare("settings");
        WebScreens.declare("alerts");
        fr.eriniumgroup.skyzer.web.demo.WebTestActions.register();
        fr.eriniumgroup.skyzer.web.demo.WebTestMenu.init();
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, SkyzerClientConfig.SPEC);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> fr.eriniumgroup.skyzer.client.web.ClientWebSetup.init(modBus));
    }

    /** Posé par le code client ; avant cela (ou sur un serveur) les paquets reçus sont ignorés. */
    public static void setClientSink(WebClientSink sink) {
        clientSink = sink;
    }

    private static WebClientSink sink() {
        WebClientSink s = clientSink;
        return s != null ? s : NOOP;
    }

    private static final WebClientSink NOOP = new WebClientSink() {
        @Override
        public void open(S2CWebOpen m) {}

        @Override
        public void state(S2CWebState m) {}

        @Override
        public void patch(S2CWebPatch m) {}

        @Override
        public void close(String screen) {}
    };
}
