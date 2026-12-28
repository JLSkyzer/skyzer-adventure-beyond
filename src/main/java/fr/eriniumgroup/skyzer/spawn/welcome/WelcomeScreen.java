package fr.eriniumgroup.skyzer.spawn.welcome;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** Écran d'accueil : règles, guide, liens ; le staff l'édite dans la page ({@code welcome/save}). */
public final class WelcomeScreen {

    public static final String SCREEN = "welcome";

    private WelcomeScreen() {}

    public static void declare() {
        WebScreens.declare("welcome", "skyzer_beyond.spawn.welcome.");
        WebActionRouter.register(SCREEN, "save", WelcomeScreen::onSave);
    }

    public static void open(ServerPlayer p, @Nullable BlockPos pos) {
        String lang = p.getLanguage().toLowerCase(Locale.ROOT);
        JsonObject init = new JsonObject();
        init.add("page", JsonParser.parseString(WelcomeContent.page(lang).toJson()));
        init.addProperty("lang", lang);
        init.addProperty("staff", Guard.realPlayer(p) && Perms.isStaff(p));
        init.addProperty("bookAvailable", WebScreens.isDeclared("book"));
        WebNet.open(p, SCREEN, init, pos);
    }

    private static void onSave(ServerPlayer p, JsonObject in) {
        if (!Guard.realPlayer(p) || !Perms.isStaff(p) || !in.has("lang") || !in.has("page") || !in.get("lang").isJsonPrimitive() || !in.get("page").isJsonObject()) {
            return;
        }
        var parsed = WelcomePage.parse(in.get("page").toString());
        boolean saved = parsed.isPresent() && WelcomeContent.save(in.get("lang").getAsString(), parsed.get());
        JsonObject o = new JsonObject();
        if (saved) {
            o.add("page", JsonParser.parseString(parsed.get().toJson()));
        }
        o.addProperty("saved", saved);
        WebNet.patch(p, SCREEN, o);
    }
}
