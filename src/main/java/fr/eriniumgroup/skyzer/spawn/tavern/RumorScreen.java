package fr.eriniumgroup.skyzer.spawn.tavern;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebScreens;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Locale;

/** Écran du Tableau des rumeurs : texte vague pour tous, indice précis acheté seulement pour l'acheteur, pour la journée. */
public final class RumorScreen {

    public static final String SCREEN = "rumeurs";
    public static final String BOARD_BLOCK = "skyzer_beyond:tableau_rumeurs";

    private RumorScreen() {}

    public static void declare() {
        WebScreens.declare("rumeurs", "skyzer_beyond.spawn.rumeurs.");
        WebActionRouter.register(SCREEN, "buy", RumorScreen::onBuy);
    }

    public static void open(ServerPlayer p, BlockPos pos) {
        WebNet.open(p, SCREEN, state(p, pos), pos);
    }

    static void refresh(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (WebSessions.current(p).filter(SCREEN::equals).isPresent()) {
                WebSessions.pos(p).ifPresent(pos -> WebNet.push(p, SCREEN, state(p, pos)));
            }
        }
    }

    static JsonObject state(ServerPlayer p, BlockPos pos) {
        RumorBoard board = RumorBoard.get(p.server);
        board.ensureToday(p.serverLevel(), pos);
        JsonObject out = new JsonObject();
        JsonArray list = new JsonArray();
        for (int i : board.visibleTo(p)) {
            Rumor r = board.rumor(i);
            JsonObject o = new JsonObject();
            o.addProperty("index", i);
            o.add("text", WebJson.text(vagueFor(p, r)));
            boolean revealed = board.isRevealed(p.getUUID(), i);
            if (r.precise() != null) {
                o.addProperty("hasPrecise", true);
                o.addProperty("cost", r.preciseCostCents());
                if (revealed) {
                    o.add("precise", WebJson.text(r.precise()));
                }
            }
            list.add(o);
        }
        out.add("rumors", list);
        out.addProperty("balance", EconomyService.get(p.server).balance(p.getUUID()));
        return out;
    }

    static Component vagueFor(ServerPlayer p, Rumor r) {
        String lang = p.getLanguage().toLowerCase(Locale.ROOT);
        String text = r.byLang().get(lang);
        if (text == null && !r.byLang().isEmpty()) {
            text = r.byLang().getOrDefault("en_us", r.byLang().values().iterator().next());
        }
        return text != null ? Component.literal(text) : r.vague();
    }

    /** Achat d'un indice précis : débit puis révélation pour ce joueur, ou rien. */
    public static boolean buy(ServerPlayer p, BlockPos pos, int index) {
        RumorBoard board = RumorBoard.get(p.server);
        Rumor r = board.rumor(index);
        if (r == null || r.precise() == null || board.isRevealed(p.getUUID(), index) || !board.visibleTo(p).contains(index)) {
            return false;
        }
        var result = EconomyService.get(p.server).debit(p.getUUID(), r.preciseCostCents(), TxType.FEE, "rumor:" + board.day() + ":" + index);
        if (!result.ok()) {
            return false;
        }
        board.reveal(p.getUUID(), index);
        return true;
    }

    private static void onBuy(ServerPlayer p, JsonObject in) {
        var pos = WebSessions.pos(p);
        if (!Guard.realPlayer(p) || pos.isEmpty() || !in.has("index") || !in.get("index").isJsonPrimitive()) {
            return;
        }
        var key = ForgeRegistries.BLOCKS.getKey(p.level().getBlockState(pos.get()).getBlock());
        if (!Guard.near(p, p.level().dimension(), pos.get(), 8) || key == null || !key.toString().equals(BOARD_BLOCK)) {
            return;
        }
        boolean ok = buy(p, pos.get(), in.get("index").getAsInt());
        JsonObject o = state(p, pos.get());
        if (!ok && !RumorBoard.get(p.server).isRevealed(p.getUUID(), in.get("index").getAsInt())) {
            o.add("message", WebJson.answer(false, Texts.tr("spawn.rumeurs.not_enough_money")));
        }
        WebNet.push(p, SCREEN, o);
    }
}
