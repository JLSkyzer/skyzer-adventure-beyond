package fr.eriniumgroup.skyzer.messenger.auto;

import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.messenger.OrderResult;
import fr.eriniumgroup.skyzer.messenger.ShipResult;
import fr.eriniumgroup.skyzer.messenger.TerminalKind;
import fr.eriniumgroup.skyzer.messenger.flight.FlightPhase;
import fr.eriniumgroup.skyzer.messenger.flight.FlightStatus;
import fr.eriniumgroup.skyzer.messenger.terminal.AbstractTerminalBlockEntity;
import fr.eriniumgroup.skyzer.messenger.terminal.ShippingTerminalBlockEntity;
import fr.eriniumgroup.skyzer.shop.CartLine;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Ce qu'un ordinateur peut demander à un terminal (sans aucun type OC2R). Tout est refusé tant que le propriétaire n'a pas
 * autorisé les ordinateurs sur ce terminal : les achats et les ports sont payés sur son compte. Fil serveur seulement.
 */
public final class TerminalApi {

    private TerminalApi() {}

    private static ServerLevel allowed(AbstractTerminalBlockEntity t) {
        return !t.isRemoved() && t.owner() != null && t.allowComputer() && t.getLevel() instanceof ServerLevel sl ? sl : null;
    }

    private static Map<String, Object> error(String code) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", false);
        m.put("error", code);
        return m;
    }

    private static String code(Component c) {
        return c.getContents() instanceof TranslatableContents t ? t.getKey() : c.getString();
    }

    /** Articles visibles du propriétaire, prix en centimes. Vide si l'ordinateur n'est pas autorisé. */
    public static List<Map<String, Object>> catalog(AbstractTerminalBlockEntity t) {
        ServerLevel l = allowed(t);
        List<Map<String, Object>> out = new ArrayList<>();
        if (l == null) {
            return out;
        }
        ShopService shop = ShopService.get(l.getServer());
        long now = l.getServer().overworld().getGameTime();
        for (Article a : shop.catalog().articles()) {
            if (!shop.visibleTo(t.owner(), a)) {
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.id());
            m.put("item", a.item().toString());
            m.put("name", a.name().resolve("en_us"));
            if (a.buyable()) {
                m.put("buyPrice", shop.buyUnitPrice(a, now));
                m.put("buyTrend", shop.buyTrend(a, now).name().toLowerCase(Locale.ROOT));
            }
            if (a.sellable()) {
                m.put("sellPrice", shop.buybackUnitPrice(a, now));
            }
            m.put("trend", shop.trend(a, now).name().toLowerCase(Locale.ROOT));
            out.add(m);
        }
        return out;
    }

    /** Solde du propriétaire en centimes ; {@code -1} si l'ordinateur n'est pas autorisé. */
    public static long balance(AbstractTerminalBlockEntity t) {
        ServerLevel l = allowed(t);
        return l == null ? -1 : EconomyService.get(l.getServer()).balance(t.owner());
    }

    public static Map<String, Object> buy(AbstractTerminalBlockEntity t, String itemOrArticleId, int count) {
        ServerLevel l = allowed(t);
        if (l == null) {
            return error("computer_disabled");
        }
        if (t.kind() != TerminalKind.ORDER && t.kind() != TerminalKind.AUTO_ORDER) {
            return error("wrong_terminal");
        }
        if (count < 1 || count > AutoOrderSettings.MAX_COUNT) {
            return error("bad_count");
        }
        ShopService shop = ShopService.get(l.getServer());
        Optional<Article> article = itemOrArticleId == null ? Optional.empty()
                : shop.catalog().article(itemOrArticleId).or(() -> shop.catalog().articles().stream()
                        .filter(a -> a.buyable() && a.item().toString().equals(itemOrArticleId)).findFirst());
        article = article.filter(Article::buyable).filter(a -> shop.visibleTo(t.owner(), a));
        if (article.isEmpty()) {
            return error("unknown_item");
        }
        List<CartLine> lines = List.of(new CartLine(article.get().id(), count));
        Map<String, Object> m = new LinkedHashMap<>();
        if (t instanceof AutoOrderTerminalBlockEntity auto) {
            if (auto.settings().trigger() != AutoTriggerMode.COMPUTER) {
                return error("wrong_mode");
            }
            MessengerService svc = MessengerService.get(l.getServer());
            boolean queued = svc.freeMessengers(t.terminalId()) - svc.queueSize(t.terminalId()) <= 0;
            if (!auto.trigger(lines, "computer")) {
                return error("queue_full");
            }
            m.put("ok", true);
            m.put("queued", queued);
            m.put("pending", auto.pendingTriggers());
            return m;
        }
        OrderResult r = MessengerService.get(l.getServer()).placeOrder(t.terminalId(), t.owner(), lines);
        if (!r.ok()) {
            return error(code(r.message()));
        }
        m.put("ok", true);
        m.put("order", r.orderId());
        m.put("total", r.totalCents());
        return m;
    }

    public static Map<String, Object> sell(AbstractTerminalBlockEntity t) {
        if (allowed(t) == null) {
            return error("computer_disabled");
        }
        ShipResult r;
        if (t instanceof AutoShippingTerminalBlockEntity auto) {
            r = auto.shipNow("computer");
        } else if (t instanceof ShippingTerminalBlockEntity manual) {
            r = manual.shipBuffer();
        } else {
            return error("wrong_terminal");
        }
        if (!r.ok()) {
            return error(code(r.message()));
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("order", r.orderId());
        m.put("fee", r.feeCents());
        return m;
    }

    private static List<Map<String, Object>> flights(AbstractTerminalBlockEntity t, boolean queuedOnly) {
        ServerLevel l = allowed(t);
        List<Map<String, Object>> out = new ArrayList<>();
        if (l == null) {
            return out;
        }
        MessengerService svc = MessengerService.get(l.getServer());
        for (FlightStatus f : svc.statusOf(t.terminalId(), l.getServer().overworld().getGameTime())) {
            if (queuedOnly && f.phase() != FlightPhase.QUEUED) {
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("kind", f.kind().name().toLowerCase(Locale.ROOT));
            m.put("phase", f.phase().name().toLowerCase(Locale.ROOT));
            m.put("order", f.orderId());
            m.put("progress", f.progressPermille());
            m.put("seconds", Math.max(0, (f.remainingTicks() + 19) / 20));
            m.put("where", f.approxPos());
            m.put("dimension", f.dimension());
            out.add(m);
        }
        return out;
    }

    public static List<Map<String, Object>> droneStatus(AbstractTerminalBlockEntity t) {
        return flights(t, false);
    }

    public static List<Map<String, Object>> queue(AbstractTerminalBlockEntity t) {
        return flights(t, true);
    }
}
