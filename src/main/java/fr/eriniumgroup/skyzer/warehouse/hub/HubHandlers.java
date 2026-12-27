package fr.eriniumgroup.skyzer.warehouse.hub;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.WarehouseSounds;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlockEntity;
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
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.LinkedHashMap;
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
    /** Types envoyés au plus, les plus nombreux d'abord, et taille totale : une page ne reçoit pas un état sans fin. */
    private static final int MAX_TYPES = 1500, MAX_CHARS = 200_000, MAX_TAG = 800;
    private static final long MAX_ASK = 1_000_000;

    /** Ce qu'un joueur a déjà sous les yeux. */
    private static final class Seen {
        final Map<String, long[]> stock = new HashMap<>();
        String live = "";
    }

    private static final Map<UUID, Seen> SEEN = new HashMap<>();

    private HubHandlers() {}

    public static void register() {
        reg("ask", (p, c) -> {
            WarehouseNet net = c.net();
            String token = string(c.in(), "item");
            ItemKey key = net == null ? null : net.stock().keySet().stream().filter(k -> k.token().equals(token)).findFirst().orElse(null);
            long n = c.in().get("count") instanceof JsonPrimitive v && v.isNumber() ? Math.max(1, Math.min(MAX_ASK, v.getAsLong())) : 1;
            if (key != null) {
                WarehouseService.Asked a = WarehouseService.get(p.server).ask(p, c.hub(), key, n);
                say(p, a.message(), a.count() > 0);
                p.playNotifySound((a.count() > 0 ? WarehouseSounds.ORDER : WarehouseSounds.DENIED).get(), SoundSource.BLOCKS, 1F, 1F);
            }
            refresh(p, c.hub());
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

    /** Différence du stock depuis le dernier envoi : jeton → objet, quantité et part promise ; {@code null} s'il n'y en a plus. */
    private static JsonObject stock(ServerPlayer p, HubBlockEntity hub, Seen seen) {
        WarehouseNet net = WarehouseService.get(p.server).net(hub);
        JsonObject out = new JsonObject();
        Map<String, long[]> now = new LinkedHashMap<>();
        if (net != null) {
            Map<ItemKey, Long> promised = WarehouseService.get(p.server).promised(net);
            int chars = 0;
            List<Map.Entry<ItemKey, Long>> all = net.stock().entrySet().stream()
                    .sorted(Map.Entry.<ItemKey, Long>comparingByValue().reversed().thenComparing(e -> e.getKey().token())).limit(MAX_TYPES).toList();
            for (Map.Entry<ItemKey, Long> e : all) {
                String token = e.getKey().token();
                long[] v = {e.getValue(), promised.getOrDefault(e.getKey(), 0L)};
                long[] old = seen.stock.get(token);
                if (old == null) {
                    JsonObject x = new JsonObject();
                    x.add("item", item(e.getKey()));
                    x.addProperty("n", v[0]);
                    x.addProperty("kept", v[1]);
                    x.addProperty("max", e.getKey().maxStack());
                    chars += x.toString().length() + token.length();
                    if (chars > MAX_CHARS) {
                        break;
                    }
                    out.add(token, x);
                } else if (old[0] != v[0] || old[1] != v[1]) {
                    JsonObject x = new JsonObject();
                    x.addProperty("n", v[0]);
                    x.addProperty("kept", v[1]);
                    out.add(token, x);
                }
                now.put(token, v);
            }
        }
        for (String gone : seen.stock.keySet()) {
            if (!now.containsKey(gone)) {
                out.add(gone, JsonNull.INSTANCE);
            }
        }
        seen.stock.clear();
        seen.stock.putAll(now);
        return out;
    }

    /** Un objet aux données énormes (livre, sac) garde son nom, pas tout son contenu. */
    private static JsonObject item(ItemKey key) {
        ItemStack s = key.stack(1);
        if (s.hasTag() && s.getTag().toString().length() > MAX_TAG) {
            Component name = s.getHoverName();
            s = new ItemStack(s.getItem()).setHoverName(name);
        }
        return WebJson.item(s);
    }

    private static JsonObject live(ServerPlayer p, HubBlockEntity hub) {
        WarehouseService service = WarehouseService.get(p.server);
        WarehouseNet net = service.net(hub);
        JsonObject o = new JsonObject();
        o.addProperty("status", (net == null ? BlockStatus.NO_DATA : hub.status()).id());
        JsonArray queue = new JsonArray();
        o.add("queue", queue);
        GarageBlockEntity lead = net == null ? null : net.lead();
        Porter porter = lead == null ? null : service.porter(lead.storeId());
        if (porter == null) {
            return o;
        }
        JsonObject robot = new JsonObject();
        boolean noRoom = porter.trip == null && !hub.deposited().isEmpty() && service.full(net, hub);
        robot.addProperty("problem", (noRoom ? Porter.Problem.FULL : porter.problem).name().toLowerCase(Locale.ROOT));
        robot.addProperty("doing", porter.trip == null ? "idle" : porter.trip.kind.name().toLowerCase(Locale.ROOT));
        robot.addProperty("slow", porter.slow || net.energy() < 1000);
        robot.addProperty("energy", net.energyCapacity() == 0 ? 0 : (int) (100 * net.energy() / net.energyCapacity()));
        o.add("robot", robot);
        double wait = 0;
        for (Trip t : service.requests(net)) {
            if (t.wanted == null) {
                continue;
            }
            double s = service.estimate(net, t, porter.cell(), porter.slow);
            wait = s < 0 || wait < 0 ? -1 : wait + s;
            JsonObject x = new JsonObject();
            x.addProperty("id", t.id.toString());
            x.add("item", item(t.wanted));
            x.addProperty("n", t.wantedCount);
            x.addProperty("name", t.playerName);
            x.addProperty("mine", p.getUUID().equals(t.player));
            x.addProperty("active", t == porter.trip);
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
