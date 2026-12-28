package fr.eriniumgroup.skyzer.client.sceau;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.client.web.WebScreen;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.sceau.crypto.ResetCode;
import fr.eriniumgroup.skyzer.sceau.login.SceauLoginNet;
import fr.eriniumgroup.skyzer.sceau.login.msg.S2CChallenge;
import fr.eriniumgroup.skyzer.sceau.net.Msgs.C2SChange;
import fr.eriniumgroup.skyzer.sceau.net.Msgs.S2CChangeChallenge;
import fr.eriniumgroup.skyzer.sceau.net.SceauNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraftforge.network.NetworkEvent;
import org.apache.logging.log4j.LogManager;

import javax.annotation.Nullable;
import java.security.MessageDigest;

/**
 * Écran du Sceau, affiché pendant la connexion (aucune action de la page ne part vers le serveur par le canal des
 * écrans web : tout passe par le canal de connexion, sous forme de preuve).
 */
public final class SceauScreen extends WebScreen {

    @Nullable
    private final Screen parent;
    private S2CChallenge challenge;
    private NetworkEvent.Context ctx;
    private byte[] expectedSignature = new byte[0];
    private volatile boolean busy;

    SceauScreen(@Nullable Screen parent, S2CChallenge challenge, NetworkEvent.Context ctx) {
        super("sceau", stateOf(challenge, false), null);
        this.parent = parent;
        this.challenge = challenge;
        this.ctx = ctx;
    }

    /** Changement de mot de passe en jeu. */
    private S2CChangeChallenge change;
    private String playerName = "";

    private SceauScreen(S2CChangeChallenge ch, String name) {
        super("sceau", changeState(ch, name, false), null);
        this.parent = null;
        this.change = ch;
        this.playerName = name;
    }

    static SceauScreen forChange(S2CChangeChallenge ch, String name) {
        return new SceauScreen(ch, name);
    }

    private static JsonObject changeState(S2CChangeChallenge c, String name, boolean busy) {
        JsonObject o = new JsonObject();
        o.addProperty("mode", "change");
        o.addProperty("name", name);
        o.addProperty("minLength", c.minLength());
        o.addProperty("messageKey", c.messageKey().isEmpty() ? null : c.messageKey());
        o.addProperty("busy", busy);
        return o;
    }

    void updateChange(S2CChangeChallenge ch) {
        this.change = ch;
        this.busy = false;
        onState(changeState(ch, playerName, false));
    }

    private static JsonObject stateOf(S2CChallenge c, boolean busy) {
        JsonObject o = new JsonObject();
        o.addProperty("mode", c.mode == S2CChallenge.LOGIN ? "login" : c.mode == S2CChallenge.RESET ? "reset" : "register");
        o.addProperty("name", c.name);
        o.addProperty("attemptsLeft", c.attemptsLeft);
        o.addProperty("deadlineMillis", c.remainingSeconds * 1000L);
        o.addProperty("minLength", c.minLength);
        o.addProperty("messageKey", c.messageKey.isEmpty() ? null : c.messageKey);
        o.addProperty("busy", busy);
        return o;
    }

    /** Nouveau défi (mauvais mot de passe) : même écran, état mis à jour. */
    void update(S2CChallenge c, NetworkEvent.Context newCtx) {
        this.challenge = c;
        this.ctx = newCtx;
        this.busy = false;
        onState(stateOf(c, false));
    }

    void accepted(byte[] serverSignature) {
        if (expectedSignature.length == 32 && !MessageDigest.isEqual(expectedSignature, serverSignature)) {
            // Le serveur a déjà décidé : on journalise seulement.
            LogManager.getLogger("skyzer-sceau").warn("Sceau: the server signature does not match (server_signature_mismatch)");
        }
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public void onPageMessage(String action, JsonObject payload) {
        switch (action) {
            case "submit" -> {
                if (busy || !payload.has("password")) {
                    return;
                }
                String pw = payload.get("password").getAsString();
                if (change != null) {
                    submitChange(pw, payload.has("current") ? payload.get("current").getAsString() : "");
                    return;
                }
                busy = true;
                onState(stateOf(challenge, true));
                S2CChallenge ch = challenge;
                NetworkEvent.Context c = ctx;
                String typed = payload.has("code") ? payload.get("code").getAsString() : "";
                SceauClientCrypto.compute(ch, pw, typed.substring(0, Math.min(typed.length(), ResetCode.MAX_TYPED))).thenAccept(r -> {
                    expectedSignature = r.expectedServerSignature();
                    SceauLoginNet.channel().reply(r.message(), c);
                });
            }
            case "disconnect", "cancel" -> disconnect();
            default -> {
            }
        }
    }

    private void submitChange(String newPw, String current) {
        busy = true;
        S2CChangeChallenge ch = change;
        onState(changeState(ch, playerName, true));
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            byte[] nonce = new byte[32];
            new java.security.SecureRandom().nextBytes(nonce);
            var proof = fr.eriniumgroup.skyzer.sceau.crypto.ScramClient.prove(current, playerName, ch.salt(), ch.iterations(), ch.serverNonce(), nonce);
            var neu = fr.eriniumgroup.skyzer.sceau.crypto.ScramClient.register(newPw, ch.newSalt(), ch.newIterations());
            SceauNet.sendToServer(new C2SChange(nonce, proof.clientProof(), neu.storedKey(), neu.serverKey()));
        });
    }

    private void disconnect() {
        if (change != null) {
            Minecraft.getInstance().setScreen(null);
            return;
        }
        ctx.getNetworkManager().disconnect(Texts.tr("sceau.kick.cancelled"));
        Minecraft.getInstance().setScreen(new JoinMultiplayerScreen(new TitleScreen()));
    }

    @Override
    public void tick() {
        super.tick();
        if (parent instanceof ConnectScreen cs) {
            cs.tick(); // sinon la connexion n'avance plus et une coupure n'est jamais traitée
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 256) {
            disconnect();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
