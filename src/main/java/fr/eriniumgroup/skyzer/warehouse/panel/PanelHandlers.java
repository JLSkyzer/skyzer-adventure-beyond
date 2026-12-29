package fr.eriniumgroup.skyzer.warehouse.panel;

import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.warehouse.WarehouseLinks;
import fr.eriniumgroup.skyzer.warehouse.remote.ChipItem;
import fr.eriniumgroup.skyzer.warehouse.remote.Link;
import fr.eriniumgroup.skyzer.warehouse.remote.Memory;
import fr.eriniumgroup.skyzer.warehouse.remote.Pending;
import fr.eriniumgroup.skyzer.warehouse.remote.RemoteBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.remote.TabletItem;
import java.util.function.Function;
import fr.eriniumgroup.skyzer.web.WebJson;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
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
        /** Le journal est à l'écran : sinon, rien n'en est envoyé. */
        boolean journal;
        /** L'onglet « Accès » est à l'écran. */
        boolean access;
        /** De loin : la puce regardée, {@code null} si le joueur n'y a plus accès d'ici. */
        @Nullable Function<ServerPlayer, ItemStack> away;
        /** Cette puce est dans une Tablette : on la change depuis la page. */
        boolean tablet;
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
        reg("priority", (p, c) -> {
            if (c.net != null) {
                int aisle = number(c.in, "aisle"), n = number(c.in, "n");
                c.net.racks.stream().filter(r -> c.net.aisles().getOrDefault(r.storeId(), -1) == aisle).forEach(r -> r.setPriority(n));
                c.net.reordered();
            }
        });
        reg("journal", (p, c) -> c.seen.journal = flag(c.in, "on"));
        reg("choose", (p, c) -> c.seen.card = string(c.in, "id"));
        reg("search", (p, c) -> c.seen.found = search(c.net != null || c.at.link != null, c.in));
        reg("wish", (p, c) -> c.seen.wish.want(wanted(p, c), OrderFeed.count(c.in, "count")));
        reg("make", (p, c) -> {
            if (c.panel != null) {
                c.seen.wish.make(p, c.panel, (text, ok) -> CraftHandlers.say(p, SCREEN, text, ok));
            } else if (c.at.link != null && c.seen.wish.key() != null) {
                WarehouseService.Asked a = WarehouseService.get(p.server).links().later(p, c.at.link, c.seen.wish.key(), c.seen.wish.count(), null);
                CraftHandlers.say(p, SCREEN, a.message(), a.count() > 0);
            }
        });
        reg("buy", (p, c) -> {
            if (c.panel != null) {
                c.seen.wish.buy(p, c.panel, c.net, OrderFeed.count(c.in, "total"), (text, ok) -> CraftHandlers.say(p, SCREEN, text, ok));
            }
        });
        reg("access", (p, c) -> c.seen.access = flag(c.in, "on"));
        reg("invite", (p, c) -> AccessFeed.invite(p, c.panel, string(c.in, "name")));
        reg("expel", (p, c) -> AccessFeed.expel(p, c.panel, uuid(string(c.in, "id"))));
        reg("right", (p, c) -> AccessFeed.right(p, c.panel, uuid(string(c.in, "id")), WarehouseRight.byId(string(c.in, "right")), flag(c.in, "on")));
        reg("chip", (p, c) -> swapChip(p, string(c.in, "id")));
        reg("rule", (p, c) -> {
            ItemKey k = OrderFeed.wanted(WarehouseService.get(p.server), c.net, string(c.in, "item"));
            if (k != null && c.panel != null && !WarehouseService.get(p.server).rule(p, c.panel, k, OrderFeed.count(c.in, "min"), OrderFeed.count(c.in, "batch"), flag(c.in, "banned"))) {
                CraftHandlers.say(p, SCREEN, Texts.tr("warehouse.rule.many"), false);
            }
        });
        reg("star", (p, c) -> {
            ItemKey k = OrderFeed.wanted(WarehouseService.get(p.server), c.net, string(c.in, "item"));
            if (k != null && c.panel != null && !WarehouseService.get(p.server).favourite(p, c.panel, k, OrderFeed.count(c.in, "count"))) {
                CraftHandlers.say(p, SCREEN, Texts.tr("warehouse.rule.many"), false);
            }
        });
        reg("again", (p, c) -> {
            WarehouseService service = WarehouseService.get(p.server);
            String token = string(c.in, "item");
            if (c.net != null) {
                service.rules(c.net).stream().filter(r -> r.again() > 0 && r.key().token().equals(token)).findFirst().ifPresent(r ->
                        service.make(p, c.panel, r.key(), r.again()).thenAccept(a -> CraftHandlers.say(p, SCREEN, a.message(), a.count() > 0)));
            }
        });
        reg("order", (p, c) -> {
            Card<ItemKey> card = OrderFeed.find(c.net, c.seen.card);
            WarehouseService.Asked a = card == null || c.panel == null ? new WarehouseService.Asked(0, Texts.tr("warehouse.order.bad")) : OrderFeed.order(p, c.panel, card, c.in);
            CraftHandlers.say(p, SCREEN, a.message(), a.count() > 0);
        });
        for (String action : OrderFeed.ACTIONS) {
            reg(action, (p, c) -> {
                if (!action.equals("stop") || !forget(p, string(c.in, "id"))) {
                    OrderFeed.act(p, c.net, action, c.in);
                }
            });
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

    /** @param panel Panneau, ou Terminal d'enregistrement vu de loin ; {@code null} s'il dort */
    private record Ctx(@Nullable WarehouseBlockEntity panel, @Nullable WarehouseNet net, Seen seen, Place at, JsonObject in) {}

    private static void reg(String action, BiConsumer<ServerPlayer, Ctx> body) {
        WebActionRouter.register(SCREEN, action, (p, in) -> {
            Seen seen = SEEN.get(p.getUUID());
            Place at = seen == null ? null : place(p, seen);
            WarehouseRight need = NEEDS.getOrDefault(action, WarehouseRight.SEE);
            if (at != null && need != WarehouseRight.SEE && !may(p, at, need)) {
                CraftHandlers.say(p, SCREEN, Texts.tr("warehouse.denied." + need.id()), false);
            } else if (at != null && (seen.away == null || AWAY.contains(action))) {
                body.accept(p, new Ctx(at.block, at.block == null ? null : WarehouseService.get(p.server).net(at.block), seen, at, in));
                Place now = place(p, seen);
                if (now != null) {
                    refresh(p, now, seen, true);
                }
            }
        });
    }

    /** L'objet que nomme la page : dans le stock, dans le dernier état connu, ou un objet simple du jeu. */
    @Nullable
    private static ItemKey wanted(ServerPlayer p, Ctx c) {
        String token = string(c.in, "item");
        return token.isEmpty() ? null : remembered(p, c.at).keySet().stream().filter(k -> k.token().equals(token)).findFirst()
                .orElseGet(() -> OrderFeed.wanted(WarehouseService.get(p.server), c.net, token));
    }

    private static boolean forget(ServerPlayer p, String id) {
        try {
            return WarehouseService.get(p.server).links().forget(UUID.fromString(id), p.getUUID());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** Ce qu'on peut faire de loin (S9.1) : voir et faire fabriquer. Le reste se règle sur place. */
    private static final java.util.Set<String> AWAY = java.util.Set.of("find", "choose", "search", "wish", "make", "buy", "order", "stop", "pause", "first", "retry", "chip", "star", "again");

    /** Droit que demande chaque action ; les autres ne font que regarder. */
    private static final Map<String, WarehouseRight> NEEDS = new HashMap<>();

    static {
        List.of("make", "buy", "order", "again", "stop", "pause", "first", "retry", "star").forEach(a -> NEEDS.put(a, WarehouseRight.CRAFT));
        List.of("jobs", "sort", "family", "priority", "rule", "rename", "zone", "invite", "expel", "right").forEach(a -> NEEDS.put(a, WarehouseRight.MANAGE));
    }

    private static boolean may(ServerPlayer p, Place at, WarehouseRight right) {
        return at.link != null ? WarehouseService.get(p.server).links().may(p, at.link, right) : at.block != null && WarehouseAccess.may(p, at.block, right);
    }

    /** D'où ce joueur regarde : un Panneau, ou une puce ({@code away}) dans une Tablette ou un Terminal distant. */
    private record Place(@Nullable WarehouseBlockEntity block, @Nullable Link link, String why) {}

    /** {@code null} : il n'est plus devant, ou n'a plus sa Tablette en main ; la page se ferme. */
    @Nullable
    private static Place place(ServerPlayer p, Seen seen) {
        if (seen.away == null) {
            PanelBlockEntity panel = usable(p, seen.pos);
            return panel == null ? null : new Place(panel, null, "");
        }
        ItemStack chip = Guard.realPlayer(p) ? seen.away.apply(p) : null;
        if (chip == null) {
            return null;
        }
        WarehouseLinks links = WarehouseService.get(p.server).links();
        Link l = links.of(chip);
        String why = chip.isEmpty() ? "no_chip" : ChipItem.id(chip) == null ? "blank" : l == null ? "revoked" : !links.may(p, l, WarehouseRight.SEE) ? "denied" : "";
        return why.isEmpty() ? new Place(links.awake(l), l, "") : new Place(null, null, why);
    }

    /** La Tablette que le joueur tient. */
    public static void openTablet(ServerPlayer p) {
        openTablet(p, null);
    }

    /** {@code look} : objet dont le stock est montré d'abord. */
    public static void openTablet(ServerPlayer p, @Nullable ItemStack look) {
        openAway(p, q -> TabletItem.held(q).isEmpty() ? null : TabletItem.chip(TabletItem.held(q)), null, look);
    }

    /** Le Terminal distant devant lequel il est. */
    public static void openRemote(ServerPlayer p, RemoteBlockEntity at) {
        BlockPos pos = at.getBlockPos();
        openAway(p, q -> Guard.near(q, q.level().dimension(), pos, 8.0) && q.level().getBlockEntity(pos) instanceof RemoteBlockEntity r && WarehouseAccess.may(q, r, WarehouseRight.SEE)
                ? r.chip().getStackInSlot(0) : null, pos, null);
    }

    private static void openAway(ServerPlayer p, Function<ServerPlayer, ItemStack> chip, @Nullable BlockPos pos, @Nullable ItemStack look) {
        Seen seen = new Seen(BlockPos.ZERO);
        seen.away = chip;
        seen.tablet = pos == null;
        Place at = place(p, seen);
        if (at != null) {
            JsonObject init = state(p, at, seen, true);
            if (look != null) {
                init.add("look", WebJson.item(look));
            }
            WebNet.open(p, SCREEN, init, pos);
            SEEN.put(p.getUUID(), seen);
        }
    }

    /** Met dans la Tablette une puce que le joueur a sur lui ; l'ancienne prend sa place. */
    private static void swapChip(ServerPlayer p, String id) {
        ItemStack tablet = TabletItem.held(p);
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize() && !tablet.isEmpty(); i++) {
            ItemStack s = inv.getItem(i);
            if (ChipItem.id(s) != null && ChipItem.id(s).toString().equals(id)) {
                ItemStack old = TabletItem.chip(tablet);
                TabletItem.setChip(tablet, s.split(1));
                if (!old.isEmpty() && !inv.add(old)) {
                    p.drop(old, false);
                }
                return;
            }
        }
    }

    /** L'en-tête de la page vue de loin : quel Entrepôt, dort-il, et les autres puces à portée de main. */
    private static JsonObject away(ServerPlayer p, Place at, boolean tablet) {
        WarehouseLinks links = WarehouseService.get(p.server).links();
        JsonObject o = new JsonObject();
        o.addProperty("why", at.why);
        o.addProperty("name", at.link == null ? "" : at.link.name());
        o.addProperty("rgb", at.link == null ? 0x64748B : at.link.rgb());
        o.addProperty("asleep", at.link != null && at.block == null);
        Memory old = at.link == null ? null : links.memory(at.link);
        o.addProperty("seen", at.block != null || old == null ? 0 : old.at());
        JsonArray chips = new JsonArray();
        for (int i = 0; tablet && i < p.getInventory().getContainerSize(); i++) {
            Link l = links.of(p.getInventory().getItem(i));
            if (l != null) {
                JsonObject x = new JsonObject();
                x.addProperty("id", l.id().toString());
                x.addProperty("name", l.name());
                x.addProperty("rgb", l.rgb());
                chips.add(x);
            }
        }
        o.add("chips", chips);
        return o;
    }

    /** Demandes de fabrication qui attendent le réveil, avant celles qui tournent. */
    private static JsonArray waiting(ServerPlayer p, Place at, JsonArray running) {
        JsonArray out = new JsonArray();
        for (Pending x : at.link == null ? List.<Pending>of() : WarehouseService.get(p.server).links().pending(at.link.store())) {
            if (x.remote() == null) {
                JsonObject o = new JsonObject();
                o.addProperty("id", x.id().toString());
                o.add("item", StockFeed.item(x.key()));
                o.addProperty("made", 0);
                o.addProperty("n", x.count());
                o.addProperty("cause", "asleep");
                o.addProperty("name", x.name());
                o.addProperty("mine", x.player().equals(p.getUUID()));
                o.add("missing", new JsonArray());
                out.add(o);
            }
        }
        out.addAll(running);
        return out;
    }

    private static Map<ItemKey, Long> remembered(ServerPlayer p, Place at) {
        Memory old = at.link == null || at.block != null ? null : WarehouseService.get(p.server).links().memory(at.link);
        return old == null ? Map.of() : old.stock();
    }

    /** Le Panneau ouvert, si le joueur y a toujours droit et s'il est resté devant. */
    @Nullable
    private static PanelBlockEntity usable(ServerPlayer p, BlockPos pos) {
        return Guard.realPlayer(p) && Guard.near(p, p.level().dimension(), pos, 8.0) && p.level().getBlockEntity(pos) instanceof PanelBlockEntity be
                && WarehouseAccess.may(p, be, WarehouseRight.SEE) ? be : null;
    }

    /** Le Garage visé, s'il est bien dans l'Entrepôt de ce Panneau. */
    private static void garage(Ctx c, java.util.function.Consumer<GarageBlockEntity> body) {
        String id = string(c.in, "id");
        if (c.net != null) {
            c.net.garages.stream().filter(g -> g.storeId().toString().equals(id)).findFirst().ifPresent(body);
        }
    }

    /** Le client joint les objets dont le nom affiché contient le texte : ce n'est qu'un filtre, relu ici. */
    private static com.google.gson.JsonArray search(boolean any, JsonObject in) {
        com.google.gson.JsonArray out = new com.google.gson.JsonArray();
        for (ItemKey k : any ? named(in) : List.<ItemKey>of()) {
            JsonObject x = new JsonObject();
            x.addProperty("token", k.token());
            x.add("item", StockFeed.item(k));
            out.add(x);
        }
        return out;
    }

    /** Objets du jeu que nomme cette recherche, relus et comptés ici. */
    public static List<ItemKey> named(JsonObject in) {
        List<ItemKey> out = new java.util.ArrayList<>();
        if (!(in.get("ids") instanceof com.google.gson.JsonArray ids)) {
            return out;
        }
        for (JsonElement e : ids) {
            ResourceLocation id = e instanceof JsonPrimitive v && v.isString() ? ResourceLocation.tryParse(v.getAsString()) : null;
            net.minecraft.world.item.Item item = id == null ? null : ForgeRegistries.ITEMS.getValue(id);
            if (item != null && item != Items.AIR && out.size() < MAX_FOUND) {
                out.add(ItemKey.of(new net.minecraft.world.item.ItemStack(item)));
            }
        }
        return out;
    }

    @Nullable
    private static UUID uuid(String s) {
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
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
        JsonObject init = state(p, new Place(panel, null, ""), seen, true);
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
            Place at = place(p, seen);
            if (at == null) {
                WebNet.close(p, SCREEN);
                SEEN.remove(id);
            } else {
                refresh(p, at, seen, server.getTickCount() % 20 == 0);
            }
        }
    }

    private static void refresh(ServerPlayer p, Place at, Seen seen, boolean all) {
        WebNet.patch(p, SCREEN, state(p, at, seen, all));
    }

    /** @param all faux : seulement ce qui bouge, les robots */
    private static JsonObject state(ServerPlayer p, Place at, Seen seen, boolean all) {
        WarehouseService service = WarehouseService.get(p.server);
        WarehouseNet net = at.block == null ? null : service.net(at.block);
        JsonObject o = new JsonObject();
        if (seen.away != null) {
            if (all) {
                seen.put(o, "away", away(p, at, seen.tablet));
                seen.put(o, "can", AccessFeed.mine(r -> may(p, at, r)));
                JsonObject stock = net == null ? seen.stock.diff(remembered(p, at), Map.of()) : seen.stock.diff(service, net);
                if (stock.size() > 0) {
                    o.add("stock", stock);
                }
                WarehouseNet live = net == null ? WarehouseNet.none() : net;
                seen.put(o, "cards", OrderFeed.cards(live));
                seen.put(o, "quote", CraftHandlers.whole(OrderFeed.quote(service, live, OrderFeed.find(live, seen.card))));
                seen.put(o, "wish", CraftHandlers.whole(net == null && at.link != null ? seen.wish.asleep() : seen.wish.json(p, service, net)));
                seen.put(o, "wanted", at.why.isEmpty() ? seen.found : new JsonArray());
                seen.put(o, "rules", OrderFeed.rules(service, live));
                seen.put(o, "orders", waiting(p, at, OrderFeed.orders(service, live, p)));
            }
            return o;
        }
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
            seen.put(o, "can", AccessFeed.mine(r -> may(p, at, r)));
            if (seen.access && at.block != null) {
                seen.put(o, "access", AccessFeed.json(p.server, at.block));
            }
            if (seen.journal && at.block instanceof PanelBlockEntity panel) {
                seen.put(o, "journal", JournalFeed.json(panel, net));
            }
            seen.put(o, "fill", new JsonPrimitive(WarehouseService.fill(net)));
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
            x.addProperty("doing", r.ridden() ? "ridden" : r.waiting ? "waiting" : r.trip == null ? "idle" : r.trip.kind.name().toLowerCase(Locale.ROOT));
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
