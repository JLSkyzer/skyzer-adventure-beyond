package fr.eriniumgroup.skyzer.domain.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.authlib.GameProfile;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.domain.Domain;
import fr.eriniumgroup.skyzer.domain.DomainIndex;
import fr.eriniumgroup.skyzer.domain.DomainPlots;
import fr.eriniumgroup.skyzer.domain.DomainResult;
import fr.eriniumgroup.skyzer.domain.DomainService;
import fr.eriniumgroup.skyzer.domain.Plot;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.essentials.player.PlayerLookup;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.UUID;

/** Écran {@code parcelle} : celle où l'on se tient, puis celles que l'on occupe. */
public final class PlotScreen {

    public static final String SCREEN = "parcelle";

    @FunctionalInterface
    private interface Action {
        DomainResult run(DomainService s, ServerPlayer p, DomainPlots.Found at, JsonObject in);
    }

    private PlotScreen() {}

    public static void register() {
        WebActionRouter.registerOpen(SCREEN, (p, payload) -> open(p));
        on("sign", (s, p, at, in) -> DomainPlots.sign(s, p, at.domain(), at.plot(), offer(in), in.get("total") instanceof JsonPrimitive v && v.isNumber() ? v.getAsLong() : -1));
        on("extend", (s, p, at, in) -> DomainPlots.extend(s, p, at.domain(), at.plot()));
        on("leave", (s, p, at, in) -> DomainPlots.leave(s, p, at.domain(), at.plot()));
        on("guest", (s, p, at, in) -> {
            GameProfile to = PlayerLookup.resolve(p.server, str(in, "name").strip()).orElse(null);
            return to == null ? DomainResult.fail("unknown_player") : DomainPlots.guest(s, p, at.domain(), at.plot(), to, true);
        });
        on("unguest", (s, p, at, in) -> {
            UUID id = uuid(str(in, "guest"));
            String name = id == null ? null : at.plot().guests().get(id);
            return name == null ? DomainResult.fail("bad_selection") : DomainPlots.guest(s, p, at.domain(), at.plot(), new GameProfile(id, name), false);
        });
        on("resell", (s, p, at, in) -> {
            OptionalLong price = Money.parse(str(in, "price"));
            boolean off = str(in, "price").isEmpty();
            return !off && price.isEmpty() ? DomainResult.fail("bad_price")
                    : DomainPlots.offer(s, p, at.domain(), at.plot(), off ? Plot.Offer.NONE : Plot.Offer.SALE, price.orElse(0), 1, 0);
        });
    }

    private static void on(String name, Action action) {
        WebActionRouter.register(SCREEN, name, (p, in) -> {
            UUID id = uuid(str(in, "id"));
            DomainService s = DomainService.get(p.server);
            DomainPlots.Found at = id == null || !Guard.realPlayer(p) ? null : DomainPlots.find(s, id);
            if (at != null) {
                WebNet.push(p, SCREEN, state(p, action.run(s, p, at, in)));
            }
        });
    }

    static Plot.Offer offer(JsonObject in) {
        return switch (str(in, "offer")) {
            case "rent" -> Plot.Offer.RENT;
            case "sale" -> Plot.Offer.SALE;
            default -> Plot.Offer.NONE;
        };
    }

    private static String str(JsonObject in, String key) {
        return in.get(key) instanceof JsonPrimitive v && v.isString() && v.getAsString().length() <= 64 ? v.getAsString() : "";
    }

    @Nullable
    private static UUID uuid(String s) {
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static void open(ServerPlayer p) {
        if (Guard.realPlayer(p)) {
            WebNet.open(p, SCREEN, state(p, null), null);
        }
    }

    public static JsonObject state(ServerPlayer p, @Nullable DomainResult message) {
        DomainService s = DomainService.get(p.server);
        List<DomainPlots.Found> l = new ArrayList<>();
        Domain d = DomainIndex.at(p.level().dimension(), p.blockPosition());
        Plot here = d == null ? null : d.plotAt(p.blockPosition());
        if (here != null) {
            l.add(new DomainPlots.Found(d, here));
        }
        DomainPlots.heldBy(s, p.getUUID()).stream().filter(f -> f.plot() != here).forEach(l::add);
        JsonObject o = new JsonObject();
        JsonArray plots = new JsonArray();
        l.forEach(f -> {
            JsonObject j = PlotJson.of(p, s, f.domain(), f.plot());
            j.addProperty("here", f.plot() == here);
            plots.add(j);
        });
        o.add("plots", plots);
        o.addProperty("balance", EconomyService.get(p.server).balance(p.getUUID()));
        if (message != null) {
            JsonObject m = new JsonObject();
            m.add("text", WebJson.text(message.text()));
            m.addProperty("ok", message.ok());
            o.add("message", m);
        }
        return o;
    }
}
