package fr.eriniumgroup.skyzer.warehouse.net;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.hub.HubBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackStorage;
import fr.eriniumgroup.skyzer.warehouse.rail.Cell;
import fr.eriniumgroup.skyzer.warehouse.rail.RailMap;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Un Entrepôt : les blocs reliés par les données, ses rails, ce que chacun dessert et l'index du stock. */
public final class WarehouseNet {

    /** Servir un bloc depuis cette case : tourner la tête vers {@code dir}, lever le mât à {@code level}. */
    public record Access(Cell cell, int dir, int level) {}

    /** Hauteur la plus haute servie : 16 blocs empilés, comptés à partir du rail. */
    public static final int MAX_LEVEL = 15;

    public final long version;
    public final Map<UUID, WarehouseBlockEntity> stores = new LinkedHashMap<>();
    public final List<RackBlockEntity> racks = new ArrayList<>();
    public final List<HubBlockEntity> hubs = new ArrayList<>();
    public final List<GarageBlockEntity> garages = new ArrayList<>();
    public RailMap rails = new RailMap(java.util.Set.of(), Map.of());
    private final Map<UUID, List<Access>> access = new HashMap<>();
    private final Map<ItemKey, Long> stock = new HashMap<>();
    /** Change à chaque mouvement de stock : une page ouverte sait si elle doit se mettre à jour. */
    public long revision;
    private final Map<Cell, Map<Cell, Double>> distances = new HashMap<>();

    WarehouseNet(long version) {
        this.version = version;
    }

    void add(WarehouseBlockEntity be) {
        stores.put(be.storeId(), be);
        if (be instanceof RackBlockEntity r) {
            racks.add(r);
            for (int i = 0; i < RackStorage.SLOTS; i++) {
                if (r.storage().key(i) != null) {
                    stock.merge(r.storage().key(i), r.storage().count(i), Long::sum);
                }
            }
        } else if (be instanceof HubBlockEntity h) {
            hubs.add(h);
        } else if (be instanceof GarageBlockEntity g) {
            garages.add(g);
        }
    }

    void addAccess(UUID store, Access a) {
        access.computeIfAbsent(store, k -> new ArrayList<>(2)).add(a);
    }

    public List<Access> access(UUID store) {
        return access.getOrDefault(store, List.of());
    }

    /** Garage qui fait rouler le robot de cet Entrepôt : le premier dans l'ordre des positions, toujours le même. */
    public GarageBlockEntity lead() {
        return garages.stream().min(java.util.Comparator.comparing(GarageBlockEntity::getBlockPos)).orElse(null);
    }

    public Map<ItemKey, Long> stock() {
        return stock;
    }

    public void stockChanged(ItemKey key, long delta) {
        revision++;
        stock.merge(key, delta, Long::sum);
        if (stock.get(key) <= 0) {
            stock.remove(key);
        }
    }

    public long energy() {
        return garages.stream().mapToLong(GarageBlockEntity::energy).sum();
    }

    public long energyCapacity() {
        return garages.stream().mapToLong(GarageBlockEntity::capacity).sum();
    }

    /** Débite cette énergie si elle y est toute. */
    public boolean spend(long fe) {
        if (energy() < fe) {
            return false;
        }
        long left = fe;
        for (GarageBlockEntity g : garages) {
            int n = (int) Math.min(left, g.energy());
            if (n > 0) {
                g.setEnergy(g.energy() - n);
                left -= n;
            }
        }
        return true;
    }

    /** Secondes de roulage entre deux cases ; infini si elles ne sont pas reliées. */
    public double seconds(Cell from, Cell to) {
        return distances.computeIfAbsent(from, rails::secondsFrom).getOrDefault(to, Double.POSITIVE_INFINITY);
    }

    /** Meilleur accès à un bloc depuis une case, mât compris ; {@code null} si aucun robot ne peut y aller. */
    @javax.annotation.Nullable
    public Access best(Cell from, UUID store) {
        Access found = null;
        double cost = Double.POSITIVE_INFINITY;
        for (Access a : access(store)) {
            double c = cost(from, a);
            if (c < cost) {
                cost = c;
                found = a;
            }
        }
        return found;
    }

    public double cost(Cell from, Access a) {
        return seconds(from, a.cell()) + a.level();
    }

    public static Cell cell(BlockPos p) {
        return new Cell(p.getX(), p.getY(), p.getZ());
    }

    public static BlockPos pos(Cell c) {
        return new BlockPos(c.x(), c.y(), c.z());
    }
}
