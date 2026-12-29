package fr.eriniumgroup.skyzer.warehouse.panel;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.warehouse.craft.CouplerBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rail.Cell;
import fr.eriniumgroup.skyzer.warehouse.rail.RailMap;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

/** L'Entrepôt vu de dessus, étage par étage. Un étage est une hauteur où passent des rails plats. */
public final class FloorPlan {

    private static final int MAX_FLOORS = 24, MAX_TILES = 6000;

    public final List<Integer> floors;
    private final WarehouseNet net;

    public FloorPlan(WarehouseNet net) {
        this.net = net;
        this.floors = net.rails.cells().stream().filter(c -> net.rails.shape(c).up() < 0 && !net.rails.shape(c).lift()).map(Cell::y).distinct().sorted()
                .limit(MAX_FLOORS).toList();
    }

    /** Étage à cette hauteur, ou le plus proche en dessous ; -1 s'il n'y en a pas. */
    public int below(double y) {
        int f = -1;
        for (int i = 0; i < floors.size() && floors.get(i) <= y + 0.01; i++) {
            f = i;
        }
        return f;
    }

    private Set<Integer> shownOn(Cell c) {
        RailMap.Shape s = net.rails.shape(c);
        if (s.up() < 0) {
            int f = floors.indexOf(c.y());
            return f < 0 ? Set.of() : Set.of(f);
        }
        Set<Integer> out = new HashSet<>();
        int low = below(c.y());
        if (low >= 0) {
            out.add(low);
        }
        if (low + 1 < floors.size()) {
            out.add(low + 1);
        }
        return out;
    }

    private static JsonArray row(int... v) {
        JsonArray a = new JsonArray();
        for (int x : v) {
            a.add(x);
        }
        return a;
    }

    /** Genre d'un rail pour la page : 0 rail, 1 pente, 2 monte-charge, 3 sens unique, 4 feu, 5 porte. */
    private static int kind(RailMap.Shape s) {
        return s.up() >= 0 ? 1 : s.lift() ? 2 : s.way() >= 0 ? 3 : s.door() ? 5 : s.axis() >= 0 ? 4 : 0;
    }

    /** Rails [x, z, étage, genre, sens] et blocs [x, z, étage, genre] : 0 Hub, 1 Garage, 2 Importeur, 3 Exporteur, 4 Station, 5 Coupleur, 6 Terminal, 7 enregistrement. */
    public JsonObject map() {
        JsonObject o = new JsonObject();
        JsonArray heights = new JsonArray(), rails = new JsonArray(), blocks = new JsonArray();
        floors.forEach(heights::add);
        for (Cell c : net.rails.cells()) {
            RailMap.Shape s = net.rails.shape(c);
            for (int f : shownOn(c)) {
                if (net.rails.isDock(c)) {
                    blocks.add(row(c.x(), c.z(), f, 1));
                } else if (rails.size() < MAX_TILES) {
                    rails.add(row(c.x(), c.z(), f, kind(s), Math.max(s.up(), s.way())));
                }
            }
        }
        net.hubs.forEach(h -> atFloor(h, (c, f) -> blocks.add(row(c.x(), c.z(), f, 0))));
        net.ports.forEach(p -> atFloor(p, (c, f) -> blocks.add(row(c.x(), c.z(), f, p.exporter() ? 3 : 2))));
        net.works.forEach(w -> atFloor(w, (c, f) -> blocks.add(row(c.x(), c.z(), f, w instanceof CouplerBlockEntity ? 5 : 4))));
        net.registrars.forEach(t -> atFloor(t, (c, f) -> blocks.add(row(c.x(), c.z(), f, 7))));
        net.outputs.forEach(t -> atFloor(t, (c, f) -> blocks.add(row(c.x(), c.z(), f, 6))));
        o.add("floors", heights);
        o.add("rails", rails);
        o.add("blocks", blocks);
        return o;
    }

    private void atFloor(WarehouseBlockEntity be, BiConsumer<Cell, Integer> out) {
        net.access(be.storeId()).stream().map(a -> floors.indexOf(a.cell().y())).filter(f -> f >= 0).distinct().forEach(f -> out.accept(WarehouseNet.cell(be.getBlockPos()), f));
    }

    private record Column(int x, int z, int floor) {}

    /** Colonnes de racks : [x, z, étage, racks, cases prises, cases en tout, couloir, famille, choisie par un joueur, ordre]. */
    public JsonArray racks() {
        Map<Column, int[]> columns = new LinkedHashMap<>();
        for (ShelfBlockEntity r : net.racks) {
            int taken = r.usedCases(), all = r.cases();
            atFloor(r, (c, f) -> {
                int[] n = columns.computeIfAbsent(new Column(c.x(), c.z(), f), k -> new int[7]);
                n[0]++;
                n[1] += taken;
                n[2] += all;
                n[3] = net.aisles().getOrDefault(r.storeId(), -1);
                n[4] = r.family() == null ? -1 : r.family().ordinal();
                n[5] = r.familyChosen() ? 1 : 0;
                n[6] = net.priority(r);
            });
        }
        JsonArray out = new JsonArray();
        columns.entrySet().stream().limit(MAX_TILES).forEach(e -> out.add(row(e.getKey().x(), e.getKey().z(), e.getKey().floor(), e.getValue()[0], e.getValue()[1],
                e.getValue()[2], e.getValue()[3], e.getValue()[4], e.getValue()[5], e.getValue()[6])));
        return out;
    }

    /** Cases d'une zone : [x, z, étage]. */
    public JsonArray cells(Set<Cell> zone) {
        JsonArray out = new JsonArray();
        zone.stream().filter(net.rails::has).forEach(c -> shownOn(c).forEach(f -> out.add(row(c.x(), c.z(), f))));
        return out;
    }

    /** Colonnes où se trouvent ces blocs : [x, z, étage]. */
    public JsonArray where(List<BlockPos> blocks) {
        Set<Column> seen = new HashSet<>();
        for (WarehouseBlockEntity be : net.stores.values()) {
            if (blocks.contains(be.getBlockPos())) {
                atFloor(be, (c, f) -> seen.add(new Column(c.x(), c.z(), f)));
            }
        }
        JsonArray out = new JsonArray();
        seen.forEach(c -> out.add(row(c.x(), c.z(), c.floor())));
        return out;
    }

    /** Rails d'un étage dans un rectangle tracé à la souris, un bloc de marge compris : on vise les racks autant que le rail. */
    public List<Cell> inside(int floor, int x0, int z0, int x1, int z1) {
        List<Cell> out = new ArrayList<>();
        if (floor < 0 || floor >= floors.size()) {
            return out;
        }
        Set<Cell> targets = new HashSet<>();
        for (ShelfBlockEntity r : net.racks) {
            BlockPos p = r.getBlockPos();
            boolean aimed = p.getX() >= x0 && p.getX() <= x1 && p.getZ() >= z0 && p.getZ() <= z1;
            for (WarehouseNet.Access a : net.access(r.storeId())) {
                Cell c = a.cell();
                if (c.y() == floors.get(floor) && (aimed || c.x() >= x0 && c.x() <= x1 && c.z() >= z0 && c.z() <= z1)) {
                    targets.add(c);
                }
            }
        }
        out.addAll(targets);
        return out;
    }
}
