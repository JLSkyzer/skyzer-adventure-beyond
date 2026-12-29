package fr.eriniumgroup.skyzer.exchange.trade;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.inspect.InspectEvents;
import fr.eriniumgroup.skyzer.essentials.util.Hidden;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebScreens;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Écran {@code trades} : avec qui échanger. Les mêmes demandes que {@code /trade}, sans connaître la commande. */
public final class TradePicker {

    public static final String SCREEN = "trades";

    private TradePicker() {}

    public static void declare() {
        WebScreens.declare("trades", "skyzer_beyond.exchange.trades.");
        WebActionRouter.registerOpen(SCREEN, (p, in) -> {
            if (Guard.realPlayer(p) && Perms.allowed(p, "trade")) {
                WebNet.open(p, SCREEN, state(p), null);
            }
        });
        WebActionRouter.register(SCREEN, "ask", (p, in) -> with(p, in, to -> {
            TradeService.RequestResult r = TradeService.get(p.server).request(p, to);
            return r == TradeService.RequestResult.SENT ? WebJson.answer(true, Texts.tr("exchange.trade.sent", to.getGameProfile().getName()))
                    : WebJson.answer(false, Texts.tr("exchange.trade.refused." + r.name().toLowerCase(Locale.ROOT)));
        }));
        // accepter ouvre la séance chez les deux : la page n'attend une réponse qu'en cas d'échec
        WebActionRouter.register(SCREEN, "accept", (p, in) -> with(p, in, from ->
                TradeService.get(p.server).accept(p, from) ? null : WebJson.answer(false, Texts.tr("exchange.trade.no_request"))));
        WebActionRouter.register(SCREEN, "deny", (p, in) -> with(p, in, from -> {
            TradeService.get(p.server).deny(p, from);
            return new JsonObject();
        }));
    }

    private interface Deed {
        /** Réponse à montrer, vide s'il n'y a rien à dire, {@code null} si la page n'est plus là. */
        @Nullable
        JsonObject on(ServerPlayer other);
    }

    private static void with(ServerPlayer p, JsonObject in, Deed deed) {
        if (!Guard.realPlayer(p) || !Perms.allowed(p, "trade")) {
            return;
        }
        ServerPlayer other = null;
        if (in.get("id") instanceof JsonPrimitive v && v.isString()) {
            try {
                UUID id = UUID.fromString(v.getAsString());
                other = seen(p).stream().filter(o -> o.getUUID().equals(id)).findFirst().orElse(null);
            } catch (IllegalArgumentException ignored) {
                // identifiant inventé : comme un joueur parti
            }
        }
        JsonObject answer = other == null ? WebJson.answer(false, Texts.tr("exchange.trades.left")) : deed.on(other);
        if (answer != null) {
            JsonObject o = state(p);
            if (answer.size() > 0) {
                o.add("message", answer);
            }
            WebNet.push(p, SCREEN, o);
        }
    }

    /** Une demande vient d'arriver à ce joueur : sa page la montre. */
    static void refresh(ServerPlayer p) {
        if (WebSessions.current(p).filter(SCREEN::equals).isPresent()) {
            WebNet.push(p, SCREEN, state(p));
        }
    }

    /** Les autres joueurs connectés, sans ceux que l'équipe cache. */
    private static List<ServerPlayer> seen(ServerPlayer p) {
        return p.server.getPlayerList().getPlayers().stream().filter(o -> o != p && (!Hidden.isHidden(o) || InspectEvents.canSeeHidden(p)))
                .sorted(Comparator.comparing(o -> o.getGameProfile().getName(), String.CASE_INSENSITIVE_ORDER)).toList();
    }

    static JsonObject state(ServerPlayer p) {
        List<UUID> waiting = TradeService.get(p.server).waiting(p.getUUID());
        JsonArray list = new JsonArray();
        for (ServerPlayer o : seen(p)) {
            JsonObject j = new JsonObject();
            j.addProperty("uuid", o.getUUID().toString());
            j.add("name", WebJson.text(Component.literal(o.getGameProfile().getName())));
            j.addProperty("asks", waiting.contains(o.getUUID()));
            TradeService.RequestResult reach = TradeService.reach(p, o);
            if (reach != TradeService.RequestResult.SENT) {
                j.add("why", WebJson.text(Texts.tr("exchange.trade.refused." + reach.name().toLowerCase(Locale.ROOT))));
            }
            list.add(j);
        }
        JsonObject s = new JsonObject();
        s.add("players", list);
        return s;
    }
}
