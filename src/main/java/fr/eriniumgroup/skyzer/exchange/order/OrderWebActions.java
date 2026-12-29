package fr.eriniumgroup.skyzer.exchange.order;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import fr.eriniumgroup.skyzer.chronicles.book.BookTabs;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.exchange.ExchangeConfig;
import fr.eriniumgroup.skyzer.exchange.common.ExchangeDelivery;
import fr.eriniumgroup.skyzer.exchange.directory.DirectorySearch;
import fr.eriniumgroup.skyzer.exchange.find.FindScreen;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Écran {@code orders}, et le bouton d'ouverture depuis la Borne. */
public final class OrderWebActions {

    public static final String SCREEN = "orders";
    private static final int PAGE_SIZE = 10;

    private OrderWebActions() {}

    public static void register() {
        WebActionRouter.registerOpen(SCREEN, OrderWebActions::open);
        WebActionRouter.register("borne", "open_orders", (p, in) -> {
            var pos = WebSessions.pos(p);
            if (pos.isPresent() && Guard.near(p, p.level().dimension(), pos.get(), 8.0)) {
                var key = ForgeRegistries.BLOCKS.getKey(p.level().getBlockState(pos.get()).getBlock());
                if (key != null && key.toString().equals("skyzer_beyond:borne")) {
                    open(p);
                }
            }
        });
        WebActionRouter.register(SCREEN, "list", (p, in) -> push(p, in, null));
        WebActionRouter.register(SCREEN, "create", OrderWebActions::create);
        WebActionRouter.register(SCREEN, "fill", (p, in) -> {
            UUID id = uuid(in);
            if (id != null) {
                push(p, in, done(OrderService.fill(p, id, num(in, "qty")), "filled"));
            }
        });
        WebActionRouter.register(SCREEN, "cancel", (p, in) -> {
            UUID id = uuid(in);
            if (id != null) {
                push(p, in, done(OrderService.cancel(p, id), "cancelled"));
            }
        });
    }

    public static void open(ServerPlayer p) {
        open(p, new JsonObject());
    }

    /** {@code item} : identifiant d'un objet, la page s'ouvre sur la demande de cet objet. */
    private static void open(ServerPlayer p, JsonObject in) {
        if (Guard.realPlayer(p) && ExchangeConfig.enabled()) {
            WebNet.open(p, SCREEN, BookTabs.decorate(p, SCREEN, FindScreen.look(state(p, new JsonObject(), null), in)), null);
        }
    }

    private static void push(ServerPlayer p, JsonObject in, String message) {
        if (Guard.realPlayer(p)) {
            WebNet.push(p, SCREEN, BookTabs.decorate(p, SCREEN, state(p, in, message)));
        }
    }

    private static String done(OrderService.Result r, String ok) {
        return r == OrderService.Result.OK ? ok : r.name().toLowerCase(Locale.ROOT);
    }

    private static String str(JsonObject in, String key) {
        if (!(in.get(key) instanceof JsonPrimitive v) || !v.isString() || v.getAsString().length() > 128) {
            return "";
        }
        return v.getAsString();
    }

    private static int num(JsonObject in, String key) {
        return in.get(key) instanceof JsonPrimitive v && v.isNumber() ? v.getAsInt() : 0;
    }

    private static UUID uuid(JsonObject in) {
        try {
            return UUID.fromString(str(in, "id"));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static void create(ServerPlayer p, JsonObject in) {
        ItemStack source;
        boolean matchNbt = false;
        if (str(in, "source").equals("hand")) {
            source = p.getMainHandItem();
            matchNbt = in.get("matchNbt") instanceof JsonPrimitive b && b.isBoolean() && b.getAsBoolean();
        } else {
            ResourceLocation id = ResourceLocation.tryParse(str(in, "item"));
            var item = id == null || !ForgeRegistries.ITEMS.containsKey(id) ? Items.AIR : ForgeRegistries.ITEMS.getValue(id);
            source = new ItemStack(item);
        }
        var price = Money.parse(str(in, "unitPrice"));
        if (source.isEmpty() || price.isEmpty()) {
            push(p, in, source.isEmpty() ? "unknown_item" : "invalid_price");
            return;
        }
        push(p, in, done(OrderService.create(p, source, matchNbt, num(in, "quantity"), price.getAsLong()), "created"));
    }

    public static JsonObject state(ServerPlayer p, JsonObject in, String message) {
        long now = System.currentTimeMillis();
        boolean mine = str(in, "view").equals("mine");
        String text = DirectorySearch.normalize(str(in, "text"));
        Set<String> ids = new HashSet<>();
        if (in.get("ids") instanceof JsonArray a) {
            for (int i = 0; i < a.size() && i < 256; i++) {
                if (a.get(i) instanceof JsonPrimitive v && v.isString()) {
                    ids.add(v.getAsString());
                }
            }
        }
        boolean can = in.get("can") instanceof JsonPrimitive c && c.isBoolean() && c.getAsBoolean();
        List<BuyOrder> found = OrderData.get(p.server).all().stream()
                .filter(o -> mine ? o.buyer().equals(p.getUUID()) : o.expiresAt() > now && !o.template().isEmpty())
                .filter(o -> mine || text.isEmpty() || matches(o, text, ids))
                .filter(o -> mine || !can || !o.buyer().equals(p.getUUID()) && have(p, o) > 0)
                .sorted(order(str(in, "sort")))
                .toList();
        int pages = Math.max(1, (found.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int page = Math.max(0, Math.min(num(in, "page"), pages - 1));
        JsonObject o = new JsonObject();
        o.addProperty("view", mine ? "mine" : "all");
        o.addProperty("page", page);
        o.addProperty("pages", pages);
        o.addProperty("balance", Money.format(EconomyService.get(p.server).balance(p.getUUID()), Money.locale(p)));
        o.addProperty("count", OrderService.countOf(p.server, p.getUUID()));
        o.addProperty("max", ExchangeConfig.orderMaxPerPlayer());
        if (!p.getMainHandItem().isEmpty()) {
            o.add("hand", WebJson.item(p.getMainHandItem().copyWithCount(1)));
        }
        JsonArray rows = new JsonArray();
        for (BuyOrder b : found.subList(Math.min(found.size(), page * PAGE_SIZE),
                Math.min(found.size(), (page + 1) * PAGE_SIZE))) {
            rows.add(row(p, b, now));
        }
        o.add("orders", rows);
        if (str(in, "view").equals("create") && !text.isEmpty()) {
            o.add("suggest", suggestions(text, ids));
        }
        if (message != null) {
            JsonObject m = new JsonObject();
            m.addProperty("key", "skyzer_beyond.exchange.orders.msg." + message);
            o.add("message", m);
        }
        return o;
    }

    private static long have(ServerPlayer p, BuyOrder o) {
        return ExchangeDelivery.countMatching(p.getInventory(), o.template(), o.matchNbt());
    }

    private static Comparator<BuyOrder> order(String sort) {
        return switch (sort) {
            case "new" -> Comparator.comparingLong(BuyOrder::createdAt).reversed();
            case "ends" -> Comparator.comparingLong(BuyOrder::expiresAt);
            default -> Comparator.comparingLong(BuyOrder::unitPriceCents).reversed().thenComparingLong(BuyOrder::createdAt);
        };
    }

    /** Objets proposés à la création d'un ordre. */
    private static JsonArray suggestions(String text, Set<String> ids) {
        JsonArray out = new JsonArray();
        for (var e : ForgeRegistries.ITEMS.getEntries()) {
            String id = e.getKey().location().toString();
            if (e.getValue() != Items.AIR && (ids.contains(id) || id.contains(text))) {
                JsonObject j = new JsonObject();
                j.addProperty("id", id);
                j.add("item", WebJson.item(new ItemStack(e.getValue())));
                out.add(j);
                if (out.size() >= 24) {
                    break;
                }
            }
        }
        return out;
    }

    private static boolean matches(BuyOrder o, String text, Set<String> ids) {
        String id = String.valueOf(ForgeRegistries.ITEMS.getKey(o.template().getItem()));
        return ids.contains(id) || id.contains(text) || DirectorySearch
                .normalize(Language.getInstance().getOrDefault(o.template().getDescriptionId())).contains(text);
    }

    private static JsonObject row(ServerPlayer p, BuyOrder b, long now) {
        JsonObject j = new JsonObject();
        j.addProperty("id", b.id().toString());
        j.add("item", WebJson.item(b.template().isEmpty() ? new ItemStack(Items.BARRIER) : b.template()));
        j.addProperty("matchNbt", b.matchNbt());
        j.addProperty("quantity", b.quantity());
        j.addProperty("remaining", b.remaining());
        j.addProperty("unitText", Money.format(b.unitPriceCents(), Money.locale(p)));
        j.add("buyer", WebJson.text(Component.literal(b.buyerName())));
        boolean mine = b.buyer().equals(p.getUUID());
        j.addProperty("mine", mine);
        if (!mine) {
            j.addProperty("have", have(p, b));
        }
        j.addProperty("hoursLeft", Math.max(0, (b.expiresAt() - now) / 3_600_000L));
        return j;
    }
}
