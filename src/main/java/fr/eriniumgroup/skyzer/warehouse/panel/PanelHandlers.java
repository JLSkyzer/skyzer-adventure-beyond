package fr.eriniumgroup.skyzer.warehouse.panel;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.craft.Card;
import fr.eriniumgroup.skyzer.warehouse.craft.CraftHandlers;
import fr.eriniumgroup.skyzer.warehouse.craft.OrderFeed;
import fr.eriniumgroup.skyzer.warehouse.craft.WishFeed;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageUpgradeItem;
import fr.eriniumgroup.skyzer.warehouse.net.BlockStatus;
import fr.eriniumgroup.skyzer.warehouse.net.PorterPackets;
import fr.eriniumgroup.skyzer.warehouse.net.S2CGlow;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.porter.Porter;
import fr.eriniumgroup.skyzer.warehouse.porter.Pose;
import fr.eriniumgroup.skyzer.warehouse.rail.Cell;
import fr.eriniumgroup.skyzer.warehouse.sort.Family;
import fr.eriniumgroup.skyzer.warehouse.trip.Trip;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * Page du Panneau de gestion (S7.1) : stock, plan en direct, robots et problèmes. Aucune action n'y déplace un objet : on
 * regarde, on fait briller, on règle les robots.
 */
public final class PanelHandlers {

    public static final String SCREEN = "warehouse_panel";
    private static final int NAME_LENGTH = 16, MAX_FOUND = 48;

    /** Ce qu'un joueur a déjà sous les yeux, partie par partie. */
    private static final class Seen {
        final BlockPos pos;
        final StockFeed stock = new StockFeed();
        final Map<String, String> parts = new HashMap<>();
        /** Objet choisi dans le stock : ses racks sont marqués sur le plan. */
        String chosen = "";
        /** Carte dont le devis est ouvert. */
        String card = "";
        final WishFeed wish = new WishFeed();
        /** Objets trouvés par la recherche et absents du stock. */
        com.google.gson.JsonArray found = new com.google.gson.JsonArray();
        long mapVersion = -1;
        @Nullable FloorPlan plan;

        Seen(BlockPos pos) {
            this.pos = pos;
        }

        /** Ajoute cette partie si elle a changé depuis le dernier envoi. */
        void put(JsonObject out, String key, JsonElement value) {
            String text = value.toString();
            if (!text.equals(parts.put(key, text))) {
                out.add(key, value);
            }
        }
    }

    private static final Map<UUID, Seen> SEEN = new HashMap<>();

    private PanelHandlers() {}

    public static void register() {
        reg("find", (p, c) -> {
            c.seen.chosen = string(c.in, "item");
            refresh(p, c.panel, c.seen, true);
        });
        reg("show", (p, c) -> glow(p, holding(c.net, StockFeed.find(c.net, string(c.in, "item")))));
        reg("problem", (p, c) -> {
            String id = string(c.in, "id");
            glow(p, c.net == null ? List.of() : c.net.stores.values().stream().filter(b -> b.status() != BlockStatus.OK && b.status().id().equals(id))
                    .map(WarehouseBlockEntity::getBlockPos).toList());
        });
        reg("jobs", (p, c) -> garage(c, g -> g.setDuty(g.duty().withJobs(flag(c.in, "fetch"), flag(c.in, "store"), flag(c.in, "sort")))));
        reg("sort", (p, c) -> {
            if (c.net != null) {
                c.net.garages.forEach(g -> g.setDuty(g.duty().withJobs(g.duty().fetch(), g.duty().store(), flag(c.in, "on"))));
            }
        });
        reg("family", (p, c) -> {
            if (c.net != null) {
                Family f = Family.byId(string(c.in, "family"));
                int aisle = number(c.in, "aisle");
                c.net.racks.stream().filter(r -> c.net.aisles().getOrDefault(r.storeId(), -1) == aisle).forEach(r -> r.setFamily(f, true));
                c.net.rested.clear();
            }
        });
        reg("choose", (p, c) -> c.seen.card = string(c.in, "id"));
        reg("search", (p, c) -> c.seen.found = search(c.net, c.in));
        reg("wish", (p, c) -> c.seen.wish.want(string(c.in, "item").isEmpty() ? null : OrderFeed.wanted(WarehouseService.get(p.server), c.net, string(c.in, "item")), OrderFeed.count(c.in, "count")));
        reg("make", (p, c) -> c.seen.wish.make(p, c.panel, (text, ok) -> CraftHandlers.say(p, SCREEN, text, ok)));
        reg("buy", (p, c) -> c.seen.wish.buy(p, c.panel, c.net, OrderFeed.count(c.in, "total"), (text, ok) -> CraftHandlers.say(p, SCREEN, text, ok)));
        reg("rule", (p, c) -> {
            ItemKey k = OrderFeed.wanted(WarehouseService.get(p.server), c.net, string(c.in, "item"));
            if (k != null && !WarehouseService.get(p.server).rule(p, c.panel, k, OrderFeed.count(c.in, "min"), flag(c.in, "banned"))) {
                CraftHandlers.say(p, SCREEN, Texts.tr("warehouse.rule.many"), false);
            }
        });
        reg("order", (p, c) -> {
            Card<ItemKey> card = OrderFeed.find(c.net, c.seen.card);
            WarehouseService.Asked a = card == null ? new WarehouseService.Asked(0, Texts.tr("warehouse.order.bad")) : OrderFeed.order(p, c.panel, card, c.in);
            CraftHandlers.say(p, SCREEN, a.message(), a.count() > 0);
        });
        for (String action : List.of("stop", "pause", "first")) {
            reg(action, (p, c) -> OrderFeed.act(p, c.net, action, c.in));
        }
        reg("rename", (p, c) -> garage(c, g -> g.setNickname(SharedConstants.filterText(string(c.in, "name")).strip())));
        reg("zone", (p, c) -> garage(c, g -> {
            if (flag(c.in, "clear")) {
                g.setDuty(g.duty().withZone(java.util.Set.of()));
            } else if (c.net != null) {
                int x0 = number(c.in, "x0"), z0 = number(c.in, "z0"), x1 = number(c.in, "x1"), z1 = number(c.in, "z1");
                List<Cell> cells = new FloorPlan(c.net).inside(number(c.in, "floor"), Math.min(x0, x1), Math.min(z0, z1), Math.max(x0, x1), Math.max(z0, z1));
                g.setDuty(g.duty().paint(cells, flag(c.in, "on")));
            }
        }));
    }

    private record Ctx(PanelBlockEntity panel, @Nullable WarehouseNet net, Seen seen, JsonObject in) {}

    private static void reg(String action, BiConsumer<ServerPlayer, Ctx> body) {
        WebActionRouter.register(SCREEN, action, (p, in) -> {
            Seen seen = SEEN.get(p.getUUID());
            PanelBlockEntity panel = seen == null ? null : usable(p, seen.pos);
            if (panel != null) {
                body.accept(p, new Ctx(panel, WarehouseService.get(p.server).net(panel), seen, in));
                refresh(p, panel, seen, true);
            }
        });
    }

    /** Le Panneau ouvert, si le joueur y a toujours droit et s'il est resté devant. */
    @Nullable
    private static PanelBlockEntity usable(ServerPlayer p, BlockPos pos) {
        return Guard.realPlayer(p) && Guard.near(p, p.level().dimension(), pos, 8.0) && p.level().getBlockEntity(pos) instanceof PanelBlockEntity be
                && WarehouseAccess.may(p, be) ? be : null;
    }

    /** Le Garage visé, s'il est bien dans l'Entrepôt de ce Panneau. */
    private static void garage(Ctx c, java.util.function.Consumer<GarageBlockEntity> body) {
        String id = string(c.in, "id");
        if (c.net != null) {
            c.net.garages.stream().filter(g -> g.storeId().toString().equals(id)).findFirst().ifPresent(body);
        }
    }

    /** Le client joint les objets dont le nom affiché contient le texte : ce n'est qu'un filtre, relu ici. */
    private static com.google.gson.JsonArray search(@Nullable WarehouseNet net, JsonObject in) {
        com.google.gson.JsonArray out = new com.google.gson.JsonArray();
        if (net == null || !(in.get("ids") instanceof com.google.gson.JsonArray ids)) {
            return out;
        }
        for (JsonElement e : ids) {
            ResourceLocation id = e instanceof JsonPrimitive v && v.isString() ? ResourceLocation.tryParse(v.getAsString()) : null;
            net.minecraft.world.item.Item item = id == null ? null : ForgeRegistries.ITEMS.getValue(id);
            if (item != null && item != Items.AIR && out.size() < MAX_FOUND) {
                ItemKey k = ItemKey.of(new net.minecraft.world.item.ItemStack(item));
                JsonObject x = new JsonObject();
                x.addProperty("token", k.token());
                x.add("item", StockFeed.item(k));
                out.add(x);
            }
        }
        return out;
    }

    private static String string(JsonObject in, String k) {
        return in.get(k) instanceof JsonPrimitive v && v.isString() && v.getAsString().length() <= 256 ? v.getAsString() : "";
    }

    private static boolean flag(JsonObject in, String k) {
        return in.get(k) instanceof JsonPrimitive v && v.isBoolean() && v.getAsBoolean();
    }

    private static int number(JsonObject in, String k) {
        return in.get(k) instanceof JsonPrimitive v && v.isNumber() ? v.getAsInt() : 0;
    }

    public static String nickname(String name) {
        return name.length() > NAME_LENGTH ? name.substring(0, NAME_LENGTH) : name;
    }

    private static List<BlockPos> holding(@Nullable WarehouseNet net, @Nullable ItemKey key) {
        return net == null || key == null ? List.of() : net.racks.stream().filter(r -> r.shelf().count(key) > 0).map(r -> r.getBlockPos()).toList();
    }

    private static void glow(ServerPlayer p, List<BlockPos> blocks) {
        if (!blocks.isEmpty()) {
            List<BlockPos> near = blocks.stream().sorted(Comparator.comparingDouble(b -> b.distSqr(p.blockPosition()))).limit(S2CGlow.MAX).toList();
            WebNet.close(p, SCREEN);
            PorterPackets.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new S2CGlow(near));
        }
    }

    public static void open(ServerPlayer p, PanelBlockEntity panel) {
        Seen seen = new Seen(panel.getBlockPos());
        JsonObject init = state(p, panel, seen, true);
        WebNet.open(p, SCREEN, init, panel.getBlockPos());
        SEEN.put(p.getUUID(), seen);
    }

    public static void tick(MinecraftServer server) {
        if (SEEN.isEmpty() || server.getTickCount() % 5 != 0) {
            return;
        }
        for (UUID id : List.copyOf(SEEN.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || WebSessions.current(p).filter(SCREEN::equals).isEmpty()) {
                SEEN.remove(id);
                continue;
            }
            Seen seen = SEEN.get(id);
            PanelBlockEntity panel = usable(p, seen.pos);
            if (panel == null) {
                WebNet.close(p, SCREEN);
                SEEN.remove(id);
            } else {
                refresh(p, panel, seen, server.getTickCount() % 20 == 0);
            }
        }
    }

    private static void refresh(ServerPlayer p, PanelBlockEntity panel, Seen seen, boolean all) {
        WebNet.patch(p, SCREEN, state(p, panel, seen, all));
    }

    /** @param all faux : seulement ce qui bouge, les robots */
    private static JsonObject state(ServerPlayer p, PanelBlockEntity panel, Seen seen, boolean all) {
        WarehouseService service = WarehouseService.get(p.server);
        WarehouseNet net = service.net(panel);
        JsonObject o = new JsonObject();
        if (net == null) {
            net = WarehouseNet.none();
        }
        if (net.version != seen.mapVersion || seen.plan == null) {
            seen.mapVersion = net.version;
            seen.plan = new FloorPlan(net);
            seen.put(o, "map", seen.plan.map());
        }
        seen.put(o, "robots", robots(service, net, seen.plan));
        if (all) {
            JsonObject stock = seen.stock.diff(service, net);
            if (stock.size() > 0) {
                o.add("stock", stock);
            }
            seen.put(o, "cards", OrderFeed.cards(net));
            seen.put(o, "quote", CraftHandlers.whole(OrderFeed.quote(service, net, OrderFeed.find(net, seen.card))));
            seen.put(o, "wish", CraftHandlers.whole(seen.wish.json(p, service, net)));
            seen.put(o, "wanted", seen.found);
            seen.put(o, "rules", OrderFeed.rules(service, net));
            seen.put(o, "orders", OrderFeed.orders(service, net, p));
            seen.put(o, "racks", seen.plan.racks());
            seen.put(o, "found", seen.plan.where(holding(net, StockFeed.find(net, seen.chosen))));
            seen.put(o, "zones", zones(net, seen.plan));
            seen.put(o, "problems", problems(service, net));
            seen.put(o, "energy", new JsonPrimitive(net.energyCapacity() == 0 ? 0 : (int) (100 * net.energy() / net.energyCapacity())));
        }
        return o;
    }

    private static JsonObject zones(WarehouseNet net, FloorPlan plan) {
        JsonObject o = new JsonObject();
        net.garages.forEach(g -> o.add(g.storeId().toString(), plan.cells(g.duty().zone())));
        return o;
    }

    private static JsonArray robots(WarehouseService service, WarehouseNet net, FloorPlan plan) {
        JsonArray out = new JsonArray();
        long now = service.now();
        for (GarageBlockEntity g : net.garages) {
            Porter r = service.porter(g.storeId());
            if (r == null) {
                continue;
            }
            Pose at = r.motion.at(now);
            JsonObject x = new JsonObject();
            x.addProperty("id", g.storeId().toString());
            x.addProperty("name", g.nickname());
            x.addProperty("x", Math.round(at.x() * 100) / 100.0);
            x.addProperty("z", Math.round(at.z() * 100) / 100.0);
            x.addProperty("floor", plan.below(at.y()));
            x.addProperty("yaw", Math.floorMod(Math.round(at.yaw()), 360));
            x.addProperty("doing", r.waiting ? "waiting" : r.trip == null ? "idle" : r.trip.kind.name().toLowerCase(Locale.ROOT));
            x.addProperty("problem", r.problem.name().toLowerCase(Locale.ROOT));
            x.addProperty("slow", r.slow);
            x.addProperty("load", r.carrying());
            x.addProperty("fetch", g.duty().fetch());
            x.addProperty("store", g.duty().store());
            x.addProperty("sort", g.duty().sort());
            x.addProperty("zone", g.duty().zone().size());
            x.addProperty("speed", g.level(GarageUpgradeItem.Kind.SPEED));
            x.addProperty("arm", g.level(GarageUpgradeItem.Kind.ARM));
            out.add(x);
        }
        return out;
    }

    /** Ce qui bloque : blocs mal reliés, regroupés par cause, et racks pleins. */
    private static JsonArray problems(WarehouseService service, WarehouseNet net) {
        JsonArray out = new JsonArray();
        Map<BlockStatus, Integer> bad = new EnumMap<>(BlockStatus.class);
        net.stores.values().stream().filter(b -> b.status() != BlockStatus.OK).forEach(b -> bad.merge(b.status(), 1, Integer::sum));
        bad.forEach((s, n) -> {
            JsonObject x = new JsonObject();
            x.addProperty("id", s.id());
            x.addProperty("n", n);
            out.add(x);
        });
        if (net.hubs.stream().anyMatch(h -> service.full(net, h))) {
            JsonObject x = new JsonObject();
            x.addProperty("id", "full");
            x.addProperty("n", 0);
            out.add(x);
        }
        return out;
    }

    public static void forget(UUID player) {
        SEEN.remove(player);
    }

    public static void clear() {
        SEEN.clear();
    }
}
