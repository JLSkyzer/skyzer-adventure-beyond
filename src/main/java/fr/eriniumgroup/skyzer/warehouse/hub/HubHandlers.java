package fr.eriniumgroup.skyzer.warehouse.hub;

import java.util.LinkedHashMap;
import com.google.gson.JsonElement;
import fr.eriniumgroup.skyzer.warehouse.trip.Basket;
import net.minecraft.SharedConstants;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.warehouse.panel.StockFeed;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.WarehouseSounds;
import fr.eriniumgroup.skyzer.warehouse.net.BlockStatus;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.porter.Porter;
import fr.eriniumgroup.skyzer.warehouse.trip.Trip;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * Page du Hub : l'état complet à l'ouverture, puis seulement ce qui change. Le Hub visé est toujours celui du menu que le
 * serveur a ouvert, jamais une position lue dans la demande.
 */
public final class HubHandlers {

    private static final String SCREEN = HubMenu.SCREEN;
    private static final long MAX_ASK = 1_000_000;

    /** Ce qu'un joueur a déjà sous les yeux. */
    private static final class Seen {
        final StockFeed stock = new StockFeed();
        String live = "";
    }

    private static final Map<UUID, Seen> SEEN = new HashMap<>();

    private HubHandlers() {}

    public static void register() {
        reg("ask", (p, c) -> {
            WarehouseNet net = c.net();
            ItemKey key = StockFeed.find(net, string(c.in(), "item"));
            long n = c.in().get("count") instanceof JsonPrimitive v && v.isNumber() ? Math.max(1, Math.min(MAX_ASK, v.getAsLong())) : 1;
            if (key != null && !WarehouseAccess.may(p, c.hub(), WarehouseRight.TAKE)) {
                deny(p, WarehouseRight.TAKE);
            } else if (key != null) {
                WarehouseService.Asked a = WarehouseService.get(p.server).ask(p, c.hub(), key, n);
                say(p, a.message(), a.count() > 0);
                p.playNotifySound((a.count() > 0 ? WarehouseSounds.ORDER : WarehouseSounds.DENIED).get(), SoundSource.BLOCKS, 1F, 1F);
            }
            refresh(p, c.hub());
        });
        reg("basket", (p, c) -> {
            Map<ItemKey, Long> items = basket(c);
            if (items.isEmpty()) {
                return;
            }
            send(p, c.hub(), items);
        });
        reg("keep", (p, c) -> {
            String name = SharedConstants.filterText(string(c.in(), "name")).strip();
            Map<ItemKey, Long> items = basket(c);
            if (!name.isEmpty() && !items.isEmpty()) {
                boolean ok = WarehouseService.get(p.server).keep(p.getUUID(), new Basket(name.length() > Basket.NAME ? name.substring(0, Basket.NAME) : name, items));
                say(p, Texts.tr(ok ? "warehouse.basket.kept" : "warehouse.basket.many"), ok);
                refresh(p, c.hub());
            }
        });
        reg("again", (p, c) -> WarehouseService.get(p.server).baskets(p.getUUID()).stream().filter(b -> b.name().equals(string(c.in(), "name"))).findFirst()
                .ifPresent(b -> send(p, c.hub(), b.items())));
        reg("drop", (p, c) -> {
            WarehouseService.get(p.server).drop(p.getUUID(), string(c.in(), "name"));
            refresh(p, c.hub());
        });
        reg("store", (p, c) -> {
            boolean known = c.in().get("known") instanceof JsonPrimitive v && v.isBoolean() && v.getAsBoolean();
            if (!WarehouseAccess.may(p, c.hub(), WarehouseRight.DEPOSIT)) {
                deny(p, WarehouseRight.DEPOSIT);
                return;
            }
            Map<ItemKey, Long> stock = c.net() == null ? Map.of() : c.net().stock();
            moved(p, ((HubMenu) p.containerMenu).storeAll(s -> !known || stock.containsKey(ItemKey.of(s))), "stored");
        });
        reg("tidy", (p, c) -> {
            if (!WarehouseAccess.may(p, c.hub(), WarehouseRight.TAKE)) {
                deny(p, WarehouseRight.TAKE);
                return;
            }
            long now = p.level().getGameTime();
            moved(p, c.hub().tidy(i -> !c.hub().output().keptFrom(i, p.getUUID(), now)), "tidied");
        });
        reg("cancel", (p, c) -> {
            try {
                WarehouseService.get(p.server).cancel(UUID.fromString(string(c.in(), "id")), p.getUUID());
            } catch (IllegalArgumentException ignored) {
                return;
            }
            refresh(p, c.hub());
        });
    }

    private static void moved(ServerPlayer p, int piles, String key) {
        say(p, piles > 0 ? Texts.tr("warehouse.hub." + key, piles) : Texts.tr("warehouse.hub.not_" + key), piles > 0);
        p.playNotifySound((piles > 0 ? WarehouseSounds.RACK_IN : WarehouseSounds.DENIED).get(), SoundSource.BLOCKS, 1F, 1F);
    }

    private static void send(ServerPlayer p, HubBlockEntity hub, Map<ItemKey, Long> items) {
        if (!WarehouseAccess.may(p, hub, WarehouseRight.TAKE)) {
            deny(p, WarehouseRight.TAKE);
            return;
        }
        WarehouseService.Asked a = WarehouseService.get(p.server).ask(p, hub, items);
        say(p, a.message(), a.count() > 0);
        p.playNotifySound((a.count() > 0 ? WarehouseSounds.ORDER : WarehouseSounds.DENIED).get(), SoundSource.BLOCKS, 1F, 1F);
        refresh(p, hub);
    }

    /** Les objets cochés, relus dans le stock : un jeton inconnu est ignoré. */
    private static Map<ItemKey, Long> basket(Ctx c) {
        Map<ItemKey, Long> m = new LinkedHashMap<>();
        if (c.in().get("items") instanceof JsonArray l) {
            for (JsonElement e : l) {
                ItemKey k = e instanceof JsonObject x ? StockFeed.find(c.net(), string(x, "item")) : null;
                long n = k != null && ((JsonObject) e).get("count") instanceof JsonPrimitive v && v.isNumber() ? Math.min(MAX_ASK, v.getAsLong()) : 0;
                if (n > 0 && m.size() < Basket.MAX_ITEMS) {
                    m.put(k, n);
                }
            }
        }
        return m;
    }

    private record Ctx(HubBlockEntity hub, @javax.annotation.Nullable WarehouseNet net, JsonObject in) {}

    private static void reg(String action, BiConsumer<ServerPlayer, Ctx> body) {
        WebActionRouter.register(SCREEN, action, (p, in) -> {
            if (Guard.realPlayer(p) && p.containerMenu instanceof HubMenu m && m.stillValid(p)
                    && p.level().getBlockEntity(m.pos()) instanceof HubBlockEntity hub) {
                body.accept(p, new Ctx(hub, WarehouseService.get(p.server).net(hub), in));
            }
        });
    }

    private static String string(JsonObject in, String k) {
        return in.get(k) instanceof JsonPrimitive v && v.isString() && v.getAsString().length() <= 256 ? v.getAsString() : "";
    }

    private static void deny(ServerPlayer p, WarehouseRight right) {
        say(p, Texts.tr("warehouse.denied." + right.id()), false);
        p.playNotifySound(WarehouseSounds.DENIED.get(), SoundSource.BLOCKS, 1F, 1F);
    }

    private static void say(ServerPlayer p, Component text, boolean ok) {
        JsonObject m = new JsonObject();
        m.add("text", WebJson.text(text));
        m.addProperty("ok", ok);
        m.addProperty("at", p.level().getGameTime());
        JsonObject o = new JsonObject();
        o.add("message", m);
        WebNet.patch(p, SCREEN, o);
    }

    public static void open(ServerPlayer p, HubBlockEntity hub) {
        BlockPos pos = hub.getBlockPos();
        Seen seen = new Seen();
        JsonObject init = new JsonObject();
        init.add("stock", stock(p, hub, seen));
        init.add("live", live(p, hub));
        seen.live = init.get("live").toString();
        WebNet.openMenu(p, new SimpleMenuProvider((id, inv, pl) -> new HubMenu(id, inv, pos, hub), Component.translatable("block.skyzer_beyond.warehouse_hub")),
                buf -> buf.writeBlockPos(pos), SCREEN, init, pos);
        SEEN.put(p.getUUID(), seen);
    }

    public static void tick(MinecraftServer server) {
        if (SEEN.isEmpty() || server.getTickCount() % 10 != 0) {
            return;
        }
        SEEN.keySet().removeIf(id -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            return p == null || !(p.containerMenu instanceof HubMenu);
        });
        for (UUID id : List.copyOf(SEEN.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p.containerMenu instanceof HubMenu m && p.level().getBlockEntity(m.pos()) instanceof HubBlockEntity hub) {
                refresh(p, hub);
            }
        }
    }

    private static void refresh(ServerPlayer p, HubBlockEntity hub) {
        Seen seen = SEEN.get(p.getUUID());
        if (seen == null) {
            return;
        }
        JsonObject o = new JsonObject();
        JsonObject stock = stock(p, hub, seen);
        if (stock.size() > 0) {
            o.add("stock", stock);
        }
        JsonObject live = live(p, hub);
        String text = live.toString();
        if (!text.equals(seen.live)) {
            seen.live = text;
            o.add("live", live);
        }
        WebNet.patch(p, SCREEN, o);
    }

    private static JsonObject stock(ServerPlayer p, HubBlockEntity hub, Seen seen) {
        WarehouseService service = WarehouseService.get(p.server);
        return seen.stock.diff(service, service.net(hub));
    }

    private static JsonObject live(ServerPlayer p, HubBlockEntity hub) {
        WarehouseService service = WarehouseService.get(p.server);
        WarehouseNet net = service.net(hub);
        JsonObject o = new JsonObject();
        o.addProperty("status", (net == null ? BlockStatus.NO_DATA : hub.status()).id());
        o.addProperty("take", WarehouseAccess.may(p, hub, WarehouseRight.TAKE));
        JsonArray kept = new JsonArray();
        for (Basket b : service.baskets(p.getUUID())) {
            JsonObject x = new JsonObject();
            x.addProperty("name", b.name());
            JsonArray items = new JsonArray();
            b.items().forEach((k, n) -> {
                JsonObject y = new JsonObject();
                y.add("item", StockFeed.item(k));
                y.addProperty("token", k.token());
                y.addProperty("n", n);
                items.add(y);
            });
            x.add("items", items);
            kept.add(x);
        }
        o.add("kept", kept);
        JsonArray queue = new JsonArray();
        o.add("queue", queue);
        List<Porter> porters = net == null ? List.of() : net.garages.stream().map(g -> service.porter(g.storeId())).toList();
        if (porters.isEmpty()) {
            return o;
        }
        List<Trip> trips = porters.stream().map(r -> r.trip).filter(java.util.Objects::nonNull).toList();
        JsonObject robot = new JsonObject();
        Porter.Problem problem = trips.isEmpty() && service.full(net, hub) ? Porter.Problem.FULL
                : porters.stream().map(r -> r.problem).filter(x -> x != Porter.Problem.NONE).findFirst().orElse(Porter.Problem.NONE);
        robot.addProperty("problem", problem.name().toLowerCase(Locale.ROOT));
        robot.addProperty("doing", trips.isEmpty() ? "idle" : trips.stream().anyMatch(t -> t.kind == Trip.Kind.FETCH || t.kind == Trip.Kind.EXPORT) ? "fetch" : "store");
        robot.addProperty("busy", trips.size());
        robot.addProperty("total", porters.size());
        robot.addProperty("slow", porters.stream().anyMatch(r -> r.slow) || net.energy() < 1000);
        robot.addProperty("energy", net.energyCapacity() == 0 ? 0 : (int) (100 * net.energy() / net.energyCapacity()));
        o.add("robot", robot);
        Map<Trip, Double> waits = service.waits(net);
        for (Trip t : service.requests(net)) {
            if (t.wanted == null) {
                continue;
            }
            double wait = waits.getOrDefault(t, -1.0);
            JsonObject x = new JsonObject();
            x.addProperty("id", t.id.toString());
            x.add("item", StockFeed.item(t.wanted));
            x.addProperty("n", t.wantedCount);
            JsonArray more = new JsonArray();
            t.basket.keySet().stream().skip(1).forEach(k -> more.add(StockFeed.item(k)));
            x.add("more", more);
            x.addProperty("name", t.playerName);
            x.addProperty("mine", p.getUUID().equals(t.player));
            x.addProperty("active", trips.contains(t));
            x.addProperty("wait", wait < 0 ? -1 : (int) Math.ceil(wait / 5) * 5);
            queue.add(x);
        }
        return o;
    }

    public static void forget(UUID player) {
        SEEN.remove(player);
    }

    public static void clear() {
        SEEN.clear();
    }
}
