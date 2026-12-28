package fr.eriniumgroup.skyzer.warehouse.craft;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.messenger.OrderResult;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.craft.smart.Planner;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.panel.StockFeed;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** L'objet qu'un joueur voudrait, tel que sa page le montre : le chemin trouvé, ce qui sera pris, ce qui manque et son prix. */
public final class WishFeed {

    /** Un devis ouvert se refait tout seul : le stock et les machines bougent. */
    private static final int AGAIN = 60;
    private static final int MAX = 100_000;

    @Nullable private ItemKey key;
    private long count, foundAt;
    /** Change à chaque demande : une réponse en retard ne remplace pas la bonne. */
    private int turn;
    private boolean searching;
    @Nullable private Planner.Plan<ItemKey> plan;

    @Nullable
    public ItemKey key() {
        return key;
    }

    public void want(@Nullable ItemKey k, long n) {
        long wanted = Math.max(1, Math.min(MAX, n));
        if (k == null || !k.equals(key) || wanted != count) {
            key = k;
            count = wanted;
            plan = null;
            searching = false;
            turn++;
        }
    }

    /** Lance ou refait le calcul s'il le faut. */
    private void search(WarehouseService service, WarehouseNet net) {
        if (searching || plan != null && service.now() - foundAt < AGAIN) {
            return;
        }
        int asked = turn;
        searching = true;
        service.plan(net, key, count).whenComplete((p, error) -> {
            if (asked == turn) {
                searching = false;
                foundAt = service.now();
                plan = error == null ? p : new Planner.Plan<>(List.of(), Map.of(), Map.of(), Planner.Outcome.NO_WAY);
            }
        });
    }

    public long count() {
        return count;
    }

    /** L'Entrepôt dort : rien à calculer, la demande attendra son réveil. */
    public JsonObject asleep() {
        JsonObject o = new JsonObject();
        if (key != null) {
            o.add("item", StockFeed.item(key));
            o.addProperty("token", key.token());
            o.addProperty("n", count);
            o.addProperty("state", "asleep");
            o.add("steps", new JsonArray());
            o.addProperty("ticks", 0);
            o.add("taken", new JsonArray());
            o.add("missing", new JsonArray());
        }
        return o;
    }

    /** Vide si aucun objet n'est choisi. */
    public JsonObject json(ServerPlayer p, WarehouseService service, @Nullable WarehouseNet net) {
        JsonObject o = new JsonObject();
        if (key == null || net == null) {
            return o;
        }
        search(service, net);
        o.add("item", StockFeed.item(key));
        o.addProperty("token", key.token());
        o.addProperty("n", count);
        o.addProperty("state", plan == null ? "searching" : plan.outcome().name().toLowerCase(java.util.Locale.ROOT));
        if (plan == null) {
            return o;
        }
        JsonArray steps = new JsonArray();
        double ticks = 0;
        for (Planner.Step<ItemKey> s : plan.steps()) {
            JsonObject x = new JsonObject();
            x.add("item", StockFeed.item(s.card().result().key()));
            x.addProperty("n", s.card().expected(s.runs()));
            x.addProperty("odds", s.card().odds());
            x.addProperty("runs", s.runs());
            x.add("machine", OrderFeed.machine(s.card().machine()));
            steps.add(x);
            double each = OrderFeed.pace(net, s.card());
            ticks = ticks < 0 || each < 0 ? -1 : ticks + each * s.runs();
        }
        o.add("steps", steps);
        o.addProperty("ticks", Math.round(ticks));
        o.add("taken", counts(plan.taken()));
        o.add("missing", counts(plan.missing()));
        JsonArray lack = new JsonArray();
        java.util.stream.Stream.concat(plan.outcome() == Planner.Outcome.NO_WAY ? java.util.stream.Stream.of(key) : java.util.stream.Stream.empty(), plan.missing().keySet().stream())
                .map(k -> service.machineFor(net, k)).filter(java.util.Objects::nonNull).distinct().limit(3).forEach(m -> lack.add(OrderFeed.machine(m)));
        o.add("lack", lack);
        Purchases.Offer offer = plan.missing().isEmpty() ? null : Purchases.offer(p, net, plan.missing());
        if (offer != null) {
            o.add("offer", offer.json());
        }
        return o;
    }

    private static JsonArray counts(Map<ItemKey, Long> m) {
        JsonArray out = new JsonArray();
        m.forEach((k, n) -> {
            JsonObject x = new JsonObject();
            x.add("item", StockFeed.item(k));
            x.addProperty("n", n);
            out.add(x);
        });
        return out;
    }

    /** Lance la fabrication ; {@code told} reçoit la réponse, plus tard. */
    public void make(ServerPlayer p, WarehouseBlockEntity from, BiConsumer<Component, Boolean> told) {
        if (key == null) {
            told.accept(Texts.tr("warehouse.order.bad"), false);
            return;
        }
        WarehouseService.get(p.server).make(p, from, key, count).thenAccept(a -> told.accept(a.message(), a.count() > 0));
    }

    /** Achète ce qui manque au prix accepté, puis lance la fabrication : elle attend la livraison. */
    public void buy(ServerPlayer p, WarehouseBlockEntity from, @Nullable WarehouseNet net, long accepted, BiConsumer<Component, Boolean> told) {
        Purchases.Offer offer = net == null || plan == null || plan.missing().isEmpty() ? null : Purchases.offer(p, net, plan.missing());
        if (offer == null) {
            told.accept(Texts.tr("warehouse.order.bad"), false);
            return;
        }
        OrderResult r = Purchases.buy(p, offer, accepted);
        if (!r.ok()) {
            told.accept(r.message(), false);
            return;
        }
        // les mêmes objets ne se rachètent pas : la commande lancée les attend
        make(p, from, (text, ok) -> told.accept(r.message(), true));
        want(null, 0);
    }
}
