package fr.eriniumgroup.skyzer.warehouse.craft;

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
        ResourceLocation r = ResourceLocation.tryParse(id);
        Block b = id.isEmpty() ? WarehouseContent.CRAFT_STATION.get() : r == null ? null : ForgeRegistries.BLOCKS.getValue(r);
        return WebJson.item(new ItemStack(b == null || b == Blocks.AIR || b.asItem() == net.minecraft.world.item.Items.AIR ? Blocks.BARRIER : b));
    }

    /** Machines collées à un Coupleur, la grille d'abord s'il y a une Station. */
    public static JsonArray machines(@Nullable WarehouseNet net) {
        JsonArray out = new JsonArray();
        for (String id : ids(net)) {
            JsonObject x = new JsonObject();
            x.addProperty("id", id);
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
        if (c == null) {
            return o;
        }
        Map<ItemKey, Long> have = net == null ? Map.of() : service.ingredients(net, c);
        List<WorkBlockEntity> able = net == null ? List.of() : net.works.stream().filter(w -> w.suits(c)).toList();
        o.add("item", StockFeed.item(c.result().key()));
        o.addProperty("each", c.gives().get(c.result().key()));
        o.addProperty("can", Lots.possible(have, c.needs()));
        o.add("machine", machine(c.machine()));
        o.addProperty("places", able.size());
        double pace = able.stream().mapToDouble(WorkBlockEntity::pace).filter(p -> p > 0).map(p -> 1 / p).sum();
        o.addProperty("ticks", pace <= 0 ? -1 : Math.round(100 / pace) / 100.0);
        JsonArray needs = new JsonArray();
        c.needs().forEach((k, n) -> {
            JsonObject x = new JsonObject();
            x.add("item", StockFeed.item(k));
            x.addProperty("n", n);
            x.addProperty("have", have.getOrDefault(k, 0L));
            needs.add(x);
        });
        o.add("needs", needs);
        return o;
    }

    public static JsonArray orders(WarehouseService service, @Nullable WarehouseNet net, ServerPlayer p) {
        JsonArray out = new JsonArray();
        for (Order o : net == null ? List.<Order>of() : service.orders(net)) {
            JsonObject x = new JsonObject();
            x.addProperty("id", o.id.toString());
            x.add("item", StockFeed.item(o.card.result().key()));
            x.addProperty("n", o.wanted());
            x.addProperty("made", Math.min(o.made, o.wanted()));
            x.addProperty("name", o.playerName);
            x.addProperty("mine", o.player.equals(p.getUUID()));
            x.addProperty("paused", o.paused);
            x.addProperty("ending", o.cancelled || o.done());
            x.addProperty("cause", o.cancelled || o.done() ? "none" : o.cause.id());
            x.addProperty("alarm", o.cause.alarming() && !o.cancelled);
            x.add("machine", machine(o.card.machine()));
            x.addProperty("places", net.works.stream().filter(w -> o.id.equals(w.order())).count());
            JsonArray missing = new JsonArray();
            if (o.cause == Cause.MISSING) {
                Lots.missing(service.ingredients(net, o.card), o.card.needs(), 1).forEach((k, n) -> missing.add(StockFeed.item(k)));
            }
            x.add("missing", missing);
            out.add(x);
        }
        return out;
    }

    // --- ce que la page demande ---

    /** Pause, priorité ou annulation ; faux si ce n'est pas une de ces demandes. */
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
            default -> false;
        };
    }

    public static WarehouseService.Asked order(ServerPlayer p, WarehouseBlockEntity from, Card<ItemKey> card, JsonObject in) {
        long n = in.get("count") instanceof JsonPrimitive v && v.isNumber() ? v.getAsLong() : 0;
        return WarehouseService.get(p.server).order(p, from, card, n);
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
