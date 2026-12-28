package fr.eriniumgroup.skyzer.warehouse.port;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.net.BlockStatus;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.panel.StockFeed;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebNet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

/** Page d'un Importeur ou d'un Exporteur. Le bloc visé est toujours celui du menu que le serveur a ouvert. */
public final class PortHandlers {

    private static final class Seen {
        final StockFeed stock = new StockFeed();
        String live = "";
    }

    private static final Map<UUID, Seen> SEEN = new HashMap<>();

    private PortHandlers() {}

    public static void register() {
        reg("filter", (port, in) -> {
            WarehouseNet net = net(port);
            ItemKey key = in.get("item") instanceof JsonPrimitive v && v.isString() && v.getAsString().length() <= 256 ? StockFeed.find(net, v.getAsString()) : null;
            if (key != null) {
                port.choose(key.stack(1));
            }
        });
        reg("keep", (port, in) -> {
            if (in.get("n") instanceof JsonPrimitive v && v.isNumber()) {
                port.setKeep(v.getAsLong());
            }
        });
        reg("up_to", (port, in) -> {
            if (in.get("n") instanceof JsonPrimitive v && v.isNumber()) {
                port.setUpTo(v.getAsLong());
            }
        });
        reg("except", (port, in) -> port.setExcept(in.get("on") instanceof JsonPrimitive v && v.isBoolean() && v.getAsBoolean()));
        reg("wear", (port, in) -> port.setAnyWear(in.get("on") instanceof JsonPrimitive v && v.isBoolean() && v.getAsBoolean()));
        reg("mode", (port, in) -> {
            if (in.get("mode") instanceof JsonPrimitive v && v.isNumber()) {
                port.setMode(PortMode.at(v.getAsInt()));
            }
        });
    }

    private static void reg(String action, BiConsumer<PortBlockEntity, JsonObject> body) {
        WebActionRouter.register(PortMenu.SCREEN, action, (p, in) -> {
            if (Guard.realPlayer(p) && p.containerMenu instanceof PortMenu m && m.stillValid(p) && p.level().getBlockEntity(m.pos()) instanceof PortBlockEntity port) {
                body.accept(port, in);
                refresh(p, port);
            }
        });
    }

    @javax.annotation.Nullable
    private static WarehouseNet net(PortBlockEntity port) {
        return WarehouseService.get(port.getLevel().getServer()).net(port);
    }

    public static void open(ServerPlayer p, PortBlockEntity port) {
        BlockPos pos = port.getBlockPos();
        Seen seen = new Seen();
        JsonObject init = new JsonObject();
        init.add("stock", seen.stock.diff(WarehouseService.get(p.server), net(port)));
        init.add("live", live(port));
        seen.live = init.get("live").toString();
        WebNet.openMenu(p, new SimpleMenuProvider((id, inv, pl) -> new PortMenu(id, inv, pos, port), port.getBlockState().getBlock().getName()),
                buf -> buf.writeBlockPos(pos), PortMenu.SCREEN, init, pos);
        SEEN.put(p.getUUID(), seen);
    }

    public static void tick(MinecraftServer server) {
        if (SEEN.isEmpty() || server.getTickCount() % 10 != 5) {
            return;
        }
        SEEN.keySet().removeIf(id -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            return p == null || !(p.containerMenu instanceof PortMenu);
        });
        for (UUID id : List.copyOf(SEEN.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p.containerMenu instanceof PortMenu m && p.level().getBlockEntity(m.pos()) instanceof PortBlockEntity port) {
                refresh(p, port);
            }
        }
    }

    private static void refresh(ServerPlayer p, PortBlockEntity port) {
        Seen seen = SEEN.get(p.getUUID());
        if (seen == null) {
            return;
        }
        JsonObject o = new JsonObject(), stock = seen.stock.diff(WarehouseService.get(p.server), net(port)), live = live(port);
        if (stock.size() > 0) {
            o.add("stock", stock);
        }
        if (!live.toString().equals(seen.live)) {
            seen.live = live.toString();
            o.add("live", live);
        }
        WebNet.patch(p, PortMenu.SCREEN, o);
    }

    private static JsonObject live(PortBlockEntity port) {
        JsonObject o = new JsonObject();
        o.addProperty("exporter", port.exporter());
        o.addProperty("status", (net(port) == null ? BlockStatus.NO_DATA : port.status()).id());
        o.addProperty("state", port.state().id());
        o.addProperty("mode", port.mode().ordinal());
        o.addProperty("keep", port.keep());
        o.addProperty("upTo", port.upTo());
        o.addProperty("except", port.except());
        o.addProperty("wear", port.anyWear());
        o.addProperty("all", port.chosen().isEmpty());
        return o;
    }

    public static void forget(UUID player) {
        SEEN.remove(player);
    }

    public static void clear() {
        SEEN.clear();
    }
}
