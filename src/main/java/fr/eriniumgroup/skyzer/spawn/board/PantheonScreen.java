package fr.eriniumgroup.skyzer.spawn.board;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.contracts.profile.AvatarJson;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.time.ZoneId;

/** Écran du Panthéon : tous les classements (50 premiers de chacun), valeurs mises en forme côté serveur. */
public final class PantheonScreen {

    public static final String SCREEN = "pantheon";
    public static final int ENTRIES = 50;

    private PantheonScreen() {}

    public static void declare() {
        WebScreens.declare("pantheon", "skyzer_beyond.spawn.pantheon.");
    }

    public static void open(ServerPlayer p, BlockPos pos) {
        WebNet.open(p, SCREEN, state(p.server), pos);
    }

    /** L'état de la page : chaque entrée porte la tête du joueur et son cadre de profil. */
    public static JsonObject state(MinecraftServer server) {
        JsonObject init = new JsonObject();
        JsonArray boards = new JsonArray();
        for (String id : Leaderboards.ids()) {
            var format = Leaderboards.format(id);
            JsonObject b = new JsonObject();
            b.addProperty("id", id);
            b.add("label", WebJson.text(Component.translatable(Leaderboards.displayKey(id))));
            b.addProperty("format", format.name());
            JsonArray entries = new JsonArray();
            for (LeaderboardEntry e : Leaderboards.topVisible(server, id, ENTRIES)) {
                JsonObject o = new JsonObject();
                o.addProperty("uuid", e.player().toString());
                o.addProperty("name", e.name());
                o.addProperty("value", e.value());
                o.addProperty("valueText", Leaderboards.valueText(format, e.value(), ZoneId.systemDefault()));
                o.add("avatar", AvatarJson.of(server, e.player()));
                entries.add(o);
            }
            b.add("entries", entries);
            boards.add(b);
        }
        init.add("boards", boards);
        return init;
    }
}
