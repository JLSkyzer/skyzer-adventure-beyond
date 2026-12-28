package fr.eriniumgroup.skyzer.warehouse.craft;

import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.warehouse.craft.smart.Machines;
import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.net.BlockStatus;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.panel.StockFeed;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.ForgeHooks;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

/** Page du Coupleur : la machine reconnue, ses cases en couleurs, le combustible. */
public final class CouplerHandlers {

    public static final String SCREEN = "warehouse_coupler";

    private static final class Seen {
        final BlockPos pos;
        String last = "";

        Seen(BlockPos pos) {
            this.pos = pos;
        }
    }

    private static final Map<UUID, Seen> SEEN = new HashMap<>();

    private CouplerHandlers() {}

    public static void register() {
        reg("role", (c, in) -> {
            String slot = OrderFeed.string(in, "slot"), role = OrderFeed.string(in, "role").toUpperCase(Locale.ROOT);
            if (c.slots(now(c)).stream().anyMatch(s -> s.key().equals(slot))) {
                try {
                    c.fix(slot, role.isEmpty() ? null : SlotProbe.Role.valueOf(role));
                } catch (IllegalArgumentException ignored) {
                    // rôle inconnu : rien ne change
                }
            }
        });
        reg("mode", (c, in) -> {
            try {
                c.link(CouplerBlockEntity.Mode.valueOf(OrderFeed.string(in, "mode").toUpperCase(Locale.ROOT)), c.color(), c.does());
            } catch (IllegalArgumentException ignored) {
                // mode inconnu : rien ne change
            }
        });
        reg("color", (c, in) -> c.link(c.mode(), (int) Math.min(CouplerBlockEntity.COLORS - 1, Math.max(0, OrderFeed.count(in, "color"))), c.does()));
        reg("does", (c, in) -> {
            String id = OrderFeed.string(in, "id");
            if (id.isEmpty() || Machines.lines().contains(id)) {
                c.link(c.mode(), c.color(), id);
            }
        });
        reg("fuel", (c, in) -> {
            String token = OrderFeed.string(in, "item");
            ItemKey k = StockFeed.find(WarehouseService.get(c.getLevel().getServer()).net(c), token);
            if (token.isEmpty() || k != null) {
                c.setFuel(k == null ? null : k.stack(1));
            }
        });
    }

    private static long now(CouplerBlockEntity c) {
        return c.getLevel().getGameTime();
    }

    private static void reg(String action, BiConsumer<CouplerBlockEntity, JsonObject> body) {
        WebActionRouter.register(SCREEN, action, (p, in) -> {
            Seen seen = SEEN.get(p.getUUID());
            CouplerBlockEntity c = seen == null ? null : usable(p, seen.pos);
            if (c != null) {
                body.accept(c, in);
                refresh(p, c, seen);
            }
        });
    }

    @Nullable
    private static CouplerBlockEntity usable(ServerPlayer p, BlockPos pos) {
        return Guard.realPlayer(p) && Guard.near(p, p.level().dimension(), pos, 8.0) && p.level().getBlockEntity(pos) instanceof CouplerBlockEntity be
                && WarehouseAccess.may(p, be, WarehouseRight.MANAGE) ? be : null;
    }

    public static void open(ServerPlayer p, CouplerBlockEntity c) {
        Seen seen = new Seen(c.getBlockPos());
        JsonObject o = state(p, c);
        seen.last = o.toString();
        WebNet.open(p, SCREEN, o, c.getBlockPos());
        SEEN.put(p.getUUID(), seen);
    }

    public static void tick(MinecraftServer server) {
        if (SEEN.isEmpty() || server.getTickCount() % 10 != 7) {
            return;
        }
        for (UUID id : List.copyOf(SEEN.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || WebSessions.current(p).filter(SCREEN::equals).isEmpty()) {
                SEEN.remove(id);
                continue;
            }
            CouplerBlockEntity c = usable(p, SEEN.get(id).pos);
            if (c == null) {
                WebNet.close(p, SCREEN);
                SEEN.remove(id);
            } else {
                refresh(p, c, SEEN.get(id));
            }
        }
    }

    private static void refresh(ServerPlayer p, CouplerBlockEntity c, Seen seen) {
        JsonObject o = state(p, c);
        String text = o.toString();
        if (!text.equals(seen.last)) {
            seen.last = text;
            WebNet.patch(p, SCREEN, o);
        }
    }

    /** Ce que le Coupleur touche, en image : la machine, à défaut le bloc lui-même (un tapis n'a pas d'objet à son nom), à défaut le Coupleur. */
    private static JsonObject face(CouplerBlockEntity c, String machine, boolean exit) {
        var be = c.machine();
        if (!exit && !machine.isEmpty() && OrderFeed.shown(machine).asItem() != Items.BARRIER) {
            return OrderFeed.machine(machine);
        }
        ItemStack block = be == null ? ItemStack.EMPTY : be.getBlockState().getBlock().getCloneItemStack(be.getLevel(), be.getBlockPos(), be.getBlockState());
        return WebJson.item(block.isEmpty() ? new ItemStack(c.getBlockState().getBlock()) : block);
    }

    private static JsonObject state(ServerPlayer p, CouplerBlockEntity c) {
        WarehouseNet net = WarehouseService.get(p.server).net(c);
        JsonObject o = new JsonObject();
        o.addProperty("status", (net == null ? BlockStatus.NO_DATA : c.status()).id());
        String machine = c.machineId();
        boolean exit = c.mode() == CouplerBlockEntity.Mode.EXIT;
        o.addProperty("found", exit ? c.machine() != null : !machine.isEmpty());
        o.addProperty("fire", c.able().size() > 1);
        o.addProperty("mode", c.mode().id());
        o.addProperty("color", c.color());
        o.addProperty("does", c.does());
        o.addProperty("paired", c.paired());
        JsonArray lines = new JsonArray();
        for (String id : c.mode() == CouplerBlockEntity.Mode.ENTRY ? Machines.lines() : List.<String>of()) {
            JsonObject x = new JsonObject();
            x.addProperty("id", id);
            x.add("item", OrderFeed.machine(id));
            lines.add(x);
        }
        o.add("lines", lines);
        o.add("machine", face(c, machine, exit));
        o.addProperty("cause", c.cause().id());
        JsonArray slots = new JsonArray();
        for (SlotProbe.Slot s : c.slots(now(c))) {
            JsonObject x = new JsonObject();
            x.addProperty("id", s.key());
            x.addProperty("face", s.face() == null ? "all" : s.face().getName());
            x.addProperty("index", s.index());
            x.addProperty("role", s.role().name().toLowerCase(Locale.ROOT));
            x.addProperty("fixed", c.fixed(s.key()));
            slots.add(x);
        }
        o.add("slots", slots);
        JsonArray work = new JsonArray();
        if (c.ticket() != null && c.ticket().runs() > 0) {
            JsonObject x = new JsonObject();
            x.add("item", StockFeed.item(c.ticket().card().result().key()));
            x.addProperty("runs", c.ticket().runs());
            JsonArray in = new JsonArray();
            c.ticket().card().needs().keySet().forEach(k -> in.add(StockFeed.item(k)));
            x.add("in", in);
            work.add(x);
        }
        o.add("work", work);
        o.addProperty("fuel", c.fuel() == null ? "" : c.fuel().token());
        JsonArray fuels = new JsonArray();
        if (c.fuel() != null && (net == null || !net.stock().containsKey(c.fuel()))) {
            fuels.add(fuel(c.fuel(), 0));
        }
        if (net != null) {
            net.stock().entrySet().stream().filter(e -> ForgeHooks.getBurnTime(e.getKey().stack(1), null) > 0)
                    .sorted(Comparator.comparing((Map.Entry<ItemKey, Long> e) -> !e.getKey().equals(c.fuel())).thenComparing(e -> -e.getValue()).thenComparing(e -> e.getKey().token()))
                    .limit(12).forEach(e -> fuels.add(fuel(e.getKey(), e.getValue())));
        }
        o.add("fuels", fuels);
        return o;
    }

    private static JsonObject fuel(ItemKey k, long n) {
        JsonObject x = new JsonObject();
        x.addProperty("id", k.token());
        x.add("item", StockFeed.item(k));
        x.addProperty("n", n);
        return x;
    }

    public static void forget(UUID player) {
        SEEN.remove(player);
    }

    public static void clear() {
        SEEN.clear();
    }
}
