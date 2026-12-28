package fr.eriniumgroup.skyzer.warehouse.remote;

import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseLinks;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.craft.CraftHandlers;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.panel.PanelHandlers;
import fr.eriniumgroup.skyzer.warehouse.panel.StockFeed;
import fr.eriniumgroup.skyzer.warehouse.trip.Trip;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebNet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Page du Terminal distant : le stock de l'Entrepôt de sa puce, les demandes, et ce que coûte un envoi. */
public final class RemoteHandlers {

    private static final String SCREEN = RemoteMenu.SCREEN;
    private static final long MAX_ASK = 100_000;

    private static final class Seen {
        final StockFeed stock = new StockFeed();
        String live = "";
    }

    private static final Map<UUID, Seen> SEEN = new HashMap<>();

    private RemoteHandlers() {}

    public static void register() {
        reg("ask", (p, c) -> {
            ItemKey key = c.see.stock.keySet().stream().filter(k -> k.token().equals(string(c.in, "item"))).findFirst().orElse(null);
            long n = c.in.get("count") instanceof JsonPrimitive v && v.isNumber() ? Math.max(1, Math.min(MAX_ASK, v.getAsLong())) : 1;
            if (key != null && c.see.link != null && !WarehouseService.get(p.server).links().may(p, c.see.link, WarehouseRight.TAKE)) {
                CraftHandlers.say(p, SCREEN, Texts.tr("warehouse.denied.take"), false);
            } else if (key != null && c.see.link != null) {
                WarehouseService.Asked a = WarehouseService.get(p.server).links().fetch(p, c.at, c.see.link, key, n);
                CraftHandlers.say(p, SCREEN, a.message(), a.count() > 0);
            }
        });
        reg("cancel", (p, c) -> {
            try {
                UUID id = UUID.fromString(string(c.in, "id"));
                if (!WarehouseService.get(p.server).cancel(id, p.getUUID())) {
                    WarehouseService.get(p.server).links().forget(id, p.getUUID());
                }
            } catch (IllegalArgumentException ignored) {
                // identifiant forgé : rien à annuler
            }
        });
        reg("panel", (p, c) -> PanelHandlers.openRemote(p, c.at));
    }

    private record Ctx(RemoteBlockEntity at, See see, JsonObject in) {}

    /** Ce que ce joueur peut voir d'ici, et ce qui l'en empêche. */
    private record See(@Nullable Link link, @Nullable RegistrarBlockEntity awake, Map<ItemKey, Long> stock, String status) {}

    private static See see(ServerPlayer p, RemoteBlockEntity at) {
        WarehouseService service = WarehouseService.get(p.server);
        WarehouseLinks links = service.links();
        ItemStack chip = at.chip().getStackInSlot(0);
        Link l = links.of(chip);
        String bad = chip.isEmpty() ? "no_chip" : ChipItem.id(chip) == null ? "blank" : l == null ? "revoked" : !links.may(p, l, WarehouseRight.SEE) ? "denied" : "";
        if (!bad.isEmpty()) {
            return new See(null, null, Map.of(), bad);
        }
        RegistrarBlockEntity awake = links.awake(l);
        WarehouseNet net = awake == null ? null : service.net(awake);
        Memory old = links.memory(l);
        return net == null ? new See(l, null, old == null ? Map.of() : old.stock(), "asleep")
                : new See(l, awake, net.stock(), at.hold() == RemoteBlockEntity.Hold.NONE ? awake.status().id() : "hold_" + at.hold().name().toLowerCase(Locale.ROOT));
    }

    private static void reg(String action, BiConsumer<ServerPlayer, Ctx> body) {
        WebActionRouter.register(SCREEN, action, (p, in) -> {
            if (Guard.realPlayer(p) && p.containerMenu instanceof RemoteMenu m && m.stillValid(p) && p.level().getBlockEntity(m.pos()) instanceof RemoteBlockEntity at) {
                body.accept(p, new Ctx(at, see(p, at), in));
                refresh(p, at);
            }
        });
    }

    private static String string(JsonObject in, String k) {
        return in.get(k) instanceof JsonPrimitive v && v.isString() && v.getAsString().length() <= 256 ? v.getAsString() : "";
    }

    public static void open(ServerPlayer p, RemoteBlockEntity at) {
        BlockPos pos = at.getBlockPos();
        Seen seen = new Seen();
        See see = see(p, at);
        JsonObject init = new JsonObject();
        init.add("stock", stock(p, see, seen));
        init.add("live", live(p, at, see));
        seen.live = init.get("live").toString();
        WebNet.openMenu(p, new SimpleMenuProvider((id, inv, pl) -> new RemoteMenu(id, inv, pos, at), at.getBlockState().getBlock().getName()),
                buf -> buf.writeBlockPos(pos), SCREEN, init, pos);
        SEEN.put(p.getUUID(), seen);
    }

    public static void tick(MinecraftServer server) {
        if (SEEN.isEmpty() || server.getTickCount() % 10 != 0) {
            return;
        }
        SEEN.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null || !(server.getPlayerList().getPlayer(id).containerMenu instanceof RemoteMenu));
        for (UUID id : List.copyOf(SEEN.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p.containerMenu instanceof RemoteMenu m && p.level().getBlockEntity(m.pos()) instanceof RemoteBlockEntity at) {
                refresh(p, at);
            }
        }
    }

    private static void refresh(ServerPlayer p, RemoteBlockEntity at) {
        Seen seen = SEEN.get(p.getUUID());
        if (seen == null) {
            return;
        }
        See see = see(p, at);
        JsonObject o = new JsonObject(), stock = stock(p, see, seen), live = live(p, at, see);
        if (stock.size() > 0) {
            o.add("stock", stock);
        }
        if (!live.toString().equals(seen.live)) {
            seen.live = live.toString();
            o.add("live", live);
        }
        WebNet.patch(p, SCREEN, o);
    }

    private static JsonObject stock(ServerPlayer p, See see, Seen seen) {
        WarehouseService service = WarehouseService.get(p.server);
        return see.awake != null ? seen.stock.diff(service, service.net(see.awake)) : seen.stock.diff(see.stock, Map.of());
    }

    private static JsonObject live(ServerPlayer p, RemoteBlockEntity at, See see) {
        WarehouseService service = WarehouseService.get(p.server);
        JsonObject o = new JsonObject(), power = new JsonObject();
        o.addProperty("status", see.status);
        power.addProperty("problem", "none");
        power.addProperty("doing", "idle");
        power.addProperty("total", 1);
        power.addProperty("energy", (int) (100 * at.energy() / RemoteBlockEntity.CAPACITY));
        o.add("robot", power);
        JsonArray queue = new JsonArray();
        o.add("queue", queue);
        // tout y est toujours : une clé absente d'un correctif garderait l'ancienne valeur
        o.addProperty("name", see.link == null ? "" : see.link.name());
        o.addProperty("rgb", see.link == null ? 0x64748B : see.link.rgb());
        Memory old = see.link == null || see.awake != null ? null : service.links().memory(see.link);
        o.addProperty("seen", old == null ? 0 : old.at());
        o.addProperty("price", see.link == null ? 0 : Teleport.cost(1, 1, see.link.at().dimension().equals(p.level().dimension())));
        o.addProperty("take", see.link == null || service.links().may(p, see.link, WarehouseRight.TAKE));
        if (see.link == null) {
            return o;
        }
        if (see.awake != null) {
            Map<Trip, Double> waits = service.waits(service.net(see.awake));
            see.awake.departures((id, s) -> {
                if (id.equals(at.storeId())) {
                    queue.add(row("", ItemKey.of(s), s.getCount(), "", false, true, -1));
                }
            });
            for (Trip t : service.links().trips(at.storeId())) {
                double wait = waits.getOrDefault(t, -1.0);
                queue.add(row(t.id.toString(), t.wanted, t.wantedCount, t.playerName, p.getUUID().equals(t.player), service.busy(t), wait < 0 ? -1 : (int) Math.ceil(wait / 5) * 5));
            }
        }
        for (Pending x : service.links().pending(see.link.store())) {
            if (at.storeId().equals(x.remote())) {
                queue.add(row(x.id().toString(), x.key(), x.count(), x.name(), p.getUUID().equals(x.player()), false, -1));
            }
        }
        return o;
    }

    private static JsonObject row(String id, ItemKey key, long n, String who, boolean mine, boolean active, int wait) {
        JsonObject x = new JsonObject();
        x.addProperty("id", id);
        x.add("item", key == null ? JsonNull.INSTANCE : StockFeed.item(key));
        x.addProperty("n", n);
        x.addProperty("name", who);
        x.addProperty("mine", mine);
        x.addProperty("active", active);
        x.addProperty("wait", wait);
        return x;
    }

    public static void forget(UUID player) {
        SEEN.remove(player);
    }

    public static void clear() {
        SEEN.clear();
    }
}
