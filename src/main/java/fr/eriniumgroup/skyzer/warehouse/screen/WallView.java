package fr.eriniumgroup.skyzer.warehouse.screen;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.craft.Order;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.panel.FloorPlan;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Le contenu d'un écran mural, taillé à sa taille : rien de ce qui n'y tient pas n'est envoyé. */
public final class WallView {

    /** Cases d'objets et lignes de fabrication, par bloc d'écran. */
    public static final int CELLS = 2, ROWS = 3;
    /** Carreaux d'un plan au plus : au-delà, un écran ne les distinguerait plus. */
    private static final int MAX_TILES = 4000, MAX_TAG = 800;

    private WallView() {}

    public static CompoundTag of(WarehouseService service, WarehouseNet net, ScreenBlockEntity s) {
        CompoundTag t = new CompoundTag();
        t.putString("Mode", s.mode().id());
        t.putInt("W", s.width());
        t.putInt("H", s.height());
        t.putInt("Energy", net.energyCapacity() == 0 ? 0 : (int) (100 * net.energy() / net.energyCapacity()));
        switch (s.mode()) {
            case STOCK -> stock(t, net, s);
            case ORDERS -> orders(t, service, net, s);
            case PLAN -> plan(t, net, s);
        }
        return t;
    }

    private static CompoundTag item(ItemKey k) {
        ItemStack one = k.tag() != null && k.tag().toString().length() > MAX_TAG ? new ItemStack(k.item()) : k.stack(1);
        CompoundTag t = new CompoundTag();
        t.put("Item", one.save(new CompoundTag()));
        return t;
    }

    private static void stock(CompoundTag t, WarehouseNet net, ScreenBlockEntity s) {
        int room = CELLS * CELLS * s.width() * s.height();
        Map<ItemKey, Long> all = net.stock();
        Collection<ItemKey> shown = !s.pins().isEmpty() ? s.pins()
                : all.entrySet().stream().sorted(Map.Entry.<ItemKey, Long>comparingByValue(Comparator.reverseOrder()).thenComparing(e -> e.getKey().token())).limit(room).map(Map.Entry::getKey).toList();
        ListTag l = new ListTag();
        shown.stream().limit(room).forEach(k -> {
            CompoundTag x = item(k);
            x.putLong("N", all.getOrDefault(k, 0L));
            l.add(x);
        });
        t.put("Items", l);
    }

    private static void orders(CompoundTag t, WarehouseService service, WarehouseNet net, ScreenBlockEntity s) {
        ListTag l = new ListTag();
        List<Order> all = service.orders(net).stream().filter(o -> !o.quiet).toList();
        all.stream().limit((long) ROWS * s.height()).forEach(o -> {
            CompoundTag x = item(o.card.result().key());
            x.putLong("N", Math.min(o.made, o.wanted()));
            x.putLong("Of", o.wanted());
            x.putBoolean("Held", o.paused || o.cause.alarming() || o.cause == fr.eriniumgroup.skyzer.warehouse.craft.Cause.MISSING);
            x.putString("Who", o.playerName);
            l.add(x);
        });
        t.put("Items", l);
        t.putInt("All", all.size());
    }

    /** Genres : 0 rail, 1 rack (avec son remplissage en huitièmes), puis ceux de {@link FloorPlan#map} décalés de 2. */
    private static void plan(CompoundTag t, WarehouseNet net, ScreenBlockEntity s) {
        FloorPlan plan = new FloorPlan(net);
        if (plan.floors.isEmpty()) {
            return;
        }
        int floor = s.floor() % plan.floors.size();
        List<int[]> out = new ArrayList<>();
        var map = plan.map();
        for (var e : map.getAsJsonArray("rails")) {
            var r = e.getAsJsonArray();
            if (r.get(2).getAsInt() == floor) {
                out.add(new int[] {r.get(0).getAsInt(), r.get(1).getAsInt(), 0});
            }
        }
        for (var e : plan.racks()) {
            var r = e.getAsJsonArray();
            if (r.get(2).getAsInt() == floor) {
                out.add(new int[] {r.get(0).getAsInt(), r.get(1).getAsInt(), 1 | Math.min(8, (8 * r.get(4).getAsInt() + r.get(5).getAsInt() - 1) / Math.max(1, r.get(5).getAsInt())) << 4});
            }
        }
        for (var e : map.getAsJsonArray("blocks")) {
            var r = e.getAsJsonArray();
            if (r.get(2).getAsInt() == floor) {
                out.add(new int[] {r.get(0).getAsInt(), r.get(1).getAsInt(), r.get(3).getAsInt() + 2});
            }
        }
        t.putInt("Y", plan.floors.get(floor));
        t.putInt("Next", floor + 1 < plan.floors.size() ? plan.floors.get(floor + 1) : Integer.MAX_VALUE);
        t.putString("Name", plan.floors.size() < 2 ? "" : String.valueOf(floor));
        t.putIntArray("Tiles", out.stream().limit(MAX_TILES).flatMapToInt(java.util.Arrays::stream).toArray());
    }
}
