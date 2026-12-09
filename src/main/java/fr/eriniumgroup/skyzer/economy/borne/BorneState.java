package fr.eriniumgroup.skyzer.economy.borne;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.economy.*;
import fr.eriniumgroup.skyzer.web.WebJson;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Locale;

/** État poussé à la page de la Borne : montants en nombres et en texte formaté pour la langue du joueur. */
public final class BorneState {

    public static final int PAGE = 10;

    private BorneState() {}

    public static JsonObject of(ServerPlayer p, int historyPage, @Nullable String messageKey, Object... args) {
        EconomyService e = EconomyService.get(p.server);
        Locale l = Money.locale(p);
        JsonObject o = new JsonObject();
        long bal = e.balance(p.getUUID());
        o.addProperty("balance", bal);
        o.addProperty("balanceText", Money.format(bal, l));
        o.addProperty("taxBp", EconomyConfig.payTaxBasisPoints());
        JsonArray coins = new JsonArray();
        for (Denomination d : Denomination.values()) {
            JsonObject c = new JsonObject();
            c.addProperty("id", d.id());
            c.addProperty("cents", d.value());
            c.addProperty("text", Money.format(d.value(), l));
            c.add("item", WebJson.item(new ItemStack(EconomyContent.CURRENCY.get(d).get())));
            coins.add(c);
        }
        o.add("coins", coins);
        List<TxRecord> all = e.history(p.getUUID());
        int pages = Math.max(1, (all.size() + PAGE - 1) / PAGE);
        int page = Math.max(0, Math.min(historyPage, pages - 1));
        JsonObject h = new JsonObject();
        h.addProperty("page", page);
        h.addProperty("pages", pages);
        JsonArray entries = new JsonArray();
        for (int i = page * PAGE; i < Math.min(all.size(), (page + 1) * PAGE); i++) {
            TxRecord r = all.get(i);
            JsonObject t = new JsonObject();
            t.addProperty("time", r.time());
            t.addProperty("type", r.type().name().toLowerCase(Locale.ROOT));
            t.addProperty("deltaText", Money.format(r.delta(), l));
            t.addProperty("delta", r.delta());
            t.addProperty("balanceText", Money.format(r.balanceAfter(), l));
            t.addProperty("counterpart", r.counterpart());
            t.addProperty("ref", r.ref());
            entries.add(t);
        }
        h.add("entries", entries);
        o.add("history", h);
        if (messageKey != null) {
            JsonObject m = new JsonObject();
            m.addProperty("key", messageKey);
            JsonArray a = new JsonArray();
            for (Object x : args) {
                a.add(String.valueOf(x));
            }
            m.add("args", a);
            o.add("message", m);
        }
        return o;
    }
}
