package fr.eriniumgroup.skyzer.exchange.trade;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.web.WebActionRouter;

/** Actions de la page {@code trade} : des demandes, que le service revalide. */
public final class TradeWebActions {

    private TradeWebActions() {}

    public static void register() {
        WebActionRouter.register(TradeMenu.SCREEN, "set_money", (p, in) -> {
            if (in.has("amount") && in.get("amount").isJsonPrimitive() && in.get("amount").getAsString().length() <= 32) {
                TradeService.get(p.server).setMoney(p, in.get("amount").getAsString());
            }
        });
        WebActionRouter.register(TradeMenu.SCREEN, "validate",
                (p, in) -> TradeService.get(p.server).validate(p, revision(in)));
        WebActionRouter.register(TradeMenu.SCREEN, "cancel",
                (p, in) -> TradeService.get(p.server).cancelFor(p, TradeService.CancelReason.MANUAL));
    }

    private static int revision(JsonObject in) {
        return in.has("rev") && in.get("rev").isJsonPrimitive() && in.getAsJsonPrimitive("rev").isNumber()
                ? in.get("rev").getAsInt() : -1;
    }
}
