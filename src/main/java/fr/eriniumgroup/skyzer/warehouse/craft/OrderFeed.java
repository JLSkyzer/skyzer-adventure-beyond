package fr.eriniumgroup.skyzer.warehouse.craft;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.panel.StockFeed;
import fr.eriniumgroup.skyzer.web.WebJson;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;

/** Cartes, devis et commandes tels que les pages les montrent, et les demandes qu'elles envoient. */
public final class OrderFeed {

    private OrderFeed() {}

    // --- ce que la page montre ---

    /** Le bloc d'une machine, en image ; la Station pour la grille. */
    public static JsonObject machine(String id) {
        return WebJson.item(new ItemStack(shown(id)));
    }

    /** L'objet qui montre cette machine ; une barrière si elle n'existe plus. */
    public static ItemLike shown(String id) {
        ResourceLocation r = ResourceLocation.tryParse(fr.eriniumgroup.skyzer.warehouse.craft.smart.Machines.shown(id));
        Item i = r == null ? null : ForgeRegistries.ITEMS.getValue(r);
        return id.equals(Card.SMART) ? WarehouseContent.AUTOMATION.get() : id.isEmpty() ? WarehouseContent.CRAFT_STATION.get() : i == null || i == Items.AIR ? Blocks.BARRIER : i;
    }

    /** Machines collées à un Coupleur, la grille d'abord s'il y a une Station. */
    public static JsonArray machines(@Nullable WarehouseNet net) {
        JsonArray out = new JsonArray();
        TreeSet<String> all = ids(net);
        all.add(Card.SMART);
        for (String id : all) {
            if (!id.isEmpty() && !id.equals(Card.SMART) && shown(id).asItem() == Items.BARRIER) {
                continue; // un tapis, par exemple : rien à montrer, aucune recette à lui
            }
            JsonObject x = new JsonObject();
            x.addProperty("id", id);
            x.addProperty("show", fr.eriniumgroup.skyzer.warehouse.craft.smart.Machines.shown(id));
            x.add("item", machine(id));
            out.add(x);
        }
        return out;
    }

    static TreeSet<String> ids(@Nullable WarehouseNet net) {
        TreeSet<String> ids = new TreeSet<>(List.of(""));
        if (net != null) {
            net.works.stream().filter(CouplerBlockEntity.class::isInstance).map(w -> ((CouplerBlockEntity) w).machineId()).forEach(ids::add);
        }
        return ids;
    }

    /** Toutes les cartes écrites de cet Entrepôt. */
    public static JsonArray cards(@Nullable WarehouseNet net) {
        JsonArray out = new JsonArray();
        if (net != null) {
            net.automations.forEach(a -> a.cards().forEach(w -> out.add(card(w))));
        }
        return out;
    }

    public static JsonObject card(AutomationBlockEntity.Written w) {
        JsonObject x = new JsonObject();
        x.addProperty("id", w.id().toString());
        x.addProperty("token", w.card().result().key().token());
        x.add("item", StockFeed.item(w.card().result().key()));
        x.addProperty("token", w.card().result().key().token());
        x.addProperty("n", w.card().gives().get(w.card().result().key()));
        x.add("machine", machine(w.card().machine()));
        x.addProperty("flagged", w.flagged());
        x.addProperty("smart", w.card().smart());
        x.addProperty("odds", w.card().odds());
        return x;
    }

    @Nullable
    public static Card<ItemKey> find(@Nullable WarehouseNet net, String id) {
        UUID u = uuid(id);
        return net == null || u == null ? null : net.automations.stream().map(a -> a.card(u)).filter(java.util.Objects::nonNull).map(AutomationBlockEntity.Written::card)
                .findFirst().orElse(null);
    }

    /** Devis d'une carte : ingrédients pour un tour et ce qui est libre, postes qui savent la faire, durée connue d'un tour. */
    public static JsonObject quote(WarehouseService service, @Nullable WarehouseNet net, @Nullable Card<ItemKey> c) {
        JsonObject o = new JsonObject();
        if (c == null || c.smart()) {
            return o;
        }
        Map<ItemKey, Long> have = net == null ? Map.of() : service.ingredients(net, c);
        List<WorkBlockEntity> able = net == null ? List.of() : net.works.stream().filter(w -> w.suits(c)).toList();
        o.add("item", StockFeed.item(c.result().key()));
        o.addProperty("each", c.gives().get(c.result().key()));
        o.addProperty("can", Lots.possible(have, c));
        o.addProperty("odds", c.odds());
        o.add("machine", machine(c.machine()));
        o.addProperty("places", able.size());
        double pace = pace(net, c);
        o.addProperty("ticks", pace < 0 ? -1 : Math.round(100 * pace) / 100.0);
        JsonArray needs = new JsonArray();
        c.needs().forEach((k, n) -> {
            JsonObject x = new JsonObject();
            x.add("item", StockFeed.item(k));
            long once = c.kept().getOrDefault(k, 0L);
            x.addProperty("n", n - once);
            if (once > 0) {
                x.addProperty("once", once);
            }
            x.addProperty("have", have.getOrDefault(k, 0L));
            needs.add(x);
        });
        o.add("needs", needs);
        return o;
    }

    /** Ticks par tour avec tous les postes qui savent faire cette carte ; négatif si on ne le sait pas encore. */
    static double pace(@Nullable WarehouseNet net, Card<ItemKey> c) {
        double p = net == null ? 0 : net.works.stream().filter(w -> w.suits(c)).mapToDouble(WorkBlockEntity::pace).filter(x -> x > 0).map(x -> 1 / x).sum();
        return p <= 0 ? -1 : 1 / p;
    }

    public static JsonArray orders(WarehouseService service, @Nullable WarehouseNet net, ServerPlayer p) {
        JsonArray out = new JsonArray();
        List<Order> all = net == null ? List.of() : service.orders(net);
        for (Order o : all) {
            if (o.group != null) {
                continue;
            }
            // ce qui travaille pour elle : une étape avance, donc elle avance
            List<Order> steps = all.stream().filter(s -> o.id.equals(s.group) && !s.cancelled && !s.done()).toList();
            boolean moving = !o.paused && steps.stream().anyMatch(s -> s.cause == Cause.NONE || s.cause == Cause.BUSY);
            Order held = moving ? o : steps.stream().filter(s -> s.cause.alarming()).findFirst().orElse(steps.stream().filter(s -> s.cause == Cause.MISSING && !lacks(service, net, s, steps).isEmpty()).findFirst().orElse(o));
            Cause cause = moving && !o.cause.alarming() ? Cause.NONE : held.cause;
            JsonObject x = new JsonObject();
            x.addProperty("id", o.id.toString());
            x.add("item", StockFeed.item(o.card.result().key()));
            x.addProperty("token", o.card.result().key().token());
            x.addProperty("n", o.wanted());
            x.addProperty("odds", o.card.odds());
            x.addProperty("made", Math.min(o.made, o.wanted()));
            x.addProperty("name", o.playerName);
            x.addProperty("mine", o.player.equals(p.getUUID()));
            x.addProperty("paused", o.paused);
            x.addProperty("ending", o.cancelled || o.done());
            x.addProperty("cause", o.cancelled || o.done() ? "none" : cause.id());
            x.addProperty("alarm", cause.alarming() && !o.cancelled);
            x.addProperty("auto", o.quiet);
            JsonArray chain = new JsonArray();
            for (Order s : steps) {
                JsonObject y = new JsonObject();
                y.add("item", StockFeed.item(s.card.result().key()));
                y.addProperty("made", Math.min(s.made, s.wanted()));
                y.addProperty("n", s.wanted());
                y.addProperty("on", net.works.stream().anyMatch(w -> s.id.equals(w.order())));
                chain.add(y);
            }
            x.add("steps", chain);
            x.add("machine", machine(o.card.machine()));
            x.addProperty("places", net.works.stream().filter(w -> o.id.equals(w.order())).count());
            JsonArray missing = new JsonArray();
            if (cause == Cause.MISSING) {
                lacks(service, net, held, steps).forEach(k -> missing.add(StockFeed.item(k)));
            }
            x.add("missing", missing);
            out.add(x);
        }
        return out;
    }

    /** Ce qui manque à cette commande et qu'aucune étape n'est en train de faire. */
    private static List<ItemKey> lacks(WarehouseService service, WarehouseNet net, Order o, List<Order> steps) {
        return Lots.missing(service.ingredients(net, o.card), o.card.needs(), 1).keySet().stream().filter(k -> steps.stream().noneMatch(s -> s != o && s.card.gives().containsKey(k))).toList();
    }

    /** Stocks minimums et objets interdits de cet Entrepôt. */
    public static JsonArray rules(WarehouseService service, @Nullable WarehouseNet net) {
        JsonArray out = new JsonArray();
        for (fr.eriniumgroup.skyzer.warehouse.Rule r : net == null ? List.<fr.eriniumgroup.skyzer.warehouse.Rule>of() : service.rules(net)) {
            JsonObject x = new JsonObject();
            x.addProperty("token", r.key().token());
            x.add("item", StockFeed.item(r.key()));
            x.addProperty("min", r.min());
            x.addProperty("banned", r.banned());
            x.addProperty("again", r.again());
            x.addProperty("batch", r.batch());
            x.addProperty("low", r.min() > net.stock().getOrDefault(r.key(), 0L));
            out.add(x);
        }
        return out;
    }

    /**
     * L'objet que désigne une page : un jeton du stock, d'une carte ou d'une règle, sinon l'identifiant d'un objet simple.
     * {@code null} si rien de tel n'existe.
     */
    @Nullable
    public static ItemKey wanted(WarehouseService service, @Nullable WarehouseNet net, String token) {
        ItemKey k = StockFeed.find(net, token);
        if (k == null && net != null) {
            k = java.util.stream.Stream.concat(net.automations.stream().flatMap(a -> a.cards().stream()).map(w -> w.card().result().key()), service.rules(net).stream().map(fr.eriniumgroup.skyzer.warehouse.Rule::key))
                    .filter(x -> x.token().equals(token)).findFirst().orElse(null);
        }
        ResourceLocation id = k != null ? null : ResourceLocation.tryParse(token);
        Item item = id == null ? null : ForgeRegistries.ITEMS.getValue(id);
        return item == null || item == Items.AIR ? k : ItemKey.of(new ItemStack(item));
    }

    // --- ce que la page demande ---

    /** Ce qu'on fait d'une commande en cours ; demande le droit de fabriquer. */
    public static final List<String> ACTIONS = List.of("stop", "pause", "first", "retry");

    /** Pause, priorité, nouvel essai ou annulation ; faux si ce n'est pas une de ces demandes. */
    public static boolean act(ServerPlayer p, @Nullable WarehouseNet net, String action, JsonObject in) {
        UUID id = uuid(string(in, "id"));
        if (net == null || id == null) {
            return false;
        }
        WarehouseService s = WarehouseService.get(p.server);
        return switch (action) {
            case "stop" -> s.cancelOrder(net, id);
            case "pause" -> s.pauseOrder(net, id, in.get("on") instanceof JsonPrimitive v && v.isBoolean() && v.getAsBoolean());
            case "first" -> s.orderFirst(net, id);
            case "retry" -> s.retryOrder(net, id);
            default -> false;
        };
    }

    public static WarehouseService.Asked order(ServerPlayer p, WarehouseBlockEntity from, Card<ItemKey> card, JsonObject in) {
        return WarehouseService.get(p.server).order(p, from, card, count(in, "count"));
    }

    public static long count(JsonObject in, String k) {
        return in.get(k) instanceof JsonPrimitive v && v.isNumber() ? v.getAsLong() : 0;
    }

    @Nullable
    static UUID uuid(String s) {
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    static String string(JsonObject in, String k) {
        return in.get(k) instanceof JsonPrimitive v && v.isString() && v.getAsString().length() <= 256 ? v.getAsString() : "";
    }

}
