package fr.eriniumgroup.skyzer.warehouse.net;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.hub.HubBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.sort.Aisles;
import fr.eriniumgroup.skyzer.warehouse.sort.Family;
import fr.eriniumgroup.skyzer.warehouse.rail.Cell;
import fr.eriniumgroup.skyzer.warehouse.rail.RailMap;
import fr.eriniumgroup.skyzer.warehouse.traffic.Traffic;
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
    public final List<ShelfBlockEntity> racks = new ArrayList<>();
    public final List<HubBlockEntity> hubs = new ArrayList<>();
    public final List<GarageBlockEntity> garages = new ArrayList<>();
    public final List<PortBlockEntity> ports = new ArrayList<>();
    public final List<fr.eriniumgroup.skyzer.warehouse.remote.RegistrarBlockEntity> registrars = new ArrayList<>();
    public final List<fr.eriniumgroup.skyzer.warehouse.panel.PanelBlockEntity> panels = new ArrayList<>();
    /** Une partie de l'Entrepôt est peut-être dans un chunk non chargé : ce qu'on en voit n'est pas tout. */
    public boolean cut;
    /** Postes de travail et Terminaux de dépôt. */
    public final List<fr.eriniumgroup.skyzer.warehouse.craft.WorkBlockEntity> works = new ArrayList<>();
    public final List<fr.eriniumgroup.skyzer.warehouse.craft.OutputBlockEntity> outputs = new ArrayList<>();
    public final List<fr.eriniumgroup.skyzer.warehouse.craft.AutomationBlockEntity> automations = new ArrayList<>();
    public RailMap rails = new RailMap(java.util.Set.<Cell>of(), Map.of());
    public final Traffic traffic = new Traffic();
    /** Pour chaque rail qui sert, la hauteur du premier obstacle au-dessus de lui ; {@link #MAX_LEVEL} + 1 : aucun. */
    final Map<Cell, Integer> tops = new HashMap<>();
    /** Une colonne s'est bouchée ou libérée : cet Entrepôt est à relire. */
    public boolean stale;
    public long builtAt;
    private final Map<UUID, List<Access>> access = new HashMap<>();
    private final Map<ItemKey, Long> stock = new HashMap<>();
    /** Change à chaque mouvement de stock : une page ouverte sait si elle doit se mettre à jour. */
    public long revision;
    /** Porteurs qui n'ont rien trouvé à trier, et l'état du stock à ce moment : ils ne cherchent plus tant que rien ne bouge. */
    public final Map<UUID, Long> rested = new HashMap<>();
    /** Couloirs de chaque famille, au dernier passage du tri. */
    public Map<fr.eriniumgroup.skyzer.warehouse.sort.Family, List<Integer>> homes = Map.of();
    private final Map<Object, Long> later = new HashMap<>();
    @javax.annotation.Nullable private Map<UUID, Integer> aisles;
    /** Couloirs à remplir avant (1) ou après (-1) les autres. */
    @javax.annotation.Nullable private Map<Integer, Integer> priorities;
    @javax.annotation.Nullable private Map<net.minecraft.world.item.Item, Long> totals;
    private long totalsAt;
    @javax.annotation.Nullable private List<Map.Entry<ItemKey, Long>> sorted;
    private long sortedAt;
    private final Map<Cell, Map<Cell, Double>> distances = new HashMap<>();

    WarehouseNet(long version) {
        this.version = version;
    }

    /** Aucun Entrepôt : ce que montre un Panneau posé seul. */
    public static WarehouseNet none() {
        return new WarehouseNet(0);
    }

    void add(WarehouseBlockEntity be) {
        stores.put(be.storeId(), be);
        if (be instanceof ShelfBlockEntity r) {
            racks.add(r);
            r.shelf().each((k, n) -> stock.merge(k, n, Long::sum));
        } else if (be instanceof HubBlockEntity h) {
            hubs.add(h);
        } else if (be instanceof GarageBlockEntity g) {
            garages.add(g);
        } else if (be instanceof PortBlockEntity p) {
            ports.add(p);
        } else if (be instanceof fr.eriniumgroup.skyzer.warehouse.remote.RegistrarBlockEntity r) {
            registrars.add(r);
        } else if (be instanceof fr.eriniumgroup.skyzer.warehouse.craft.WorkBlockEntity w) {
            works.add(w);
        } else if (be instanceof fr.eriniumgroup.skyzer.warehouse.craft.OutputBlockEntity o) {
            outputs.add(o);
        } else if (be instanceof fr.eriniumgroup.skyzer.warehouse.craft.AutomationBlockEntity a) {
            automations.add(a);
        } else if (be instanceof fr.eriniumgroup.skyzer.warehouse.panel.PanelBlockEntity p) {
            panels.add(p);
        }
    }

    /** Le bloc qui vient de changer ici ouvre-t-il ou ferme-t-il un passage ? Au-dessus d'un obstacle, plus rien ne compte. */
    public boolean passageChanged(net.minecraft.world.level.Level level, BlockPos pos) {
        Cell c = cell(pos);
        for (int h = 1; h <= MAX_LEVEL; h++) {
            Cell rail = c.up(-h);
            if (!rails.has(rail)) {
                continue;
            }
            Integer top = tops.get(rail);
            boolean open = top != null ? h < top : rails.shape(rail).up() >= 0; // une pente veut une case libre au-dessus d'elle
            if ((top != null ? h <= top : open && h == 1) && NetBuilder.free(level, pos) != open) {
                return true;
            }
        }
        return false;
    }

    void addAccess(UUID store, Access a) {
        access.computeIfAbsent(store, k -> new ArrayList<>(2)).add(a);
    }

    public List<Access> access(UUID store) {
        return access.getOrDefault(store, List.of());
    }

    public Map<ItemKey, Long> stock() {
        return stock;
    }

    /** Le stock, les plus nombreux d'abord : trié une fois pour tous les écrans, tant que rien ne bouge. */
    public List<Map.Entry<ItemKey, Long>> sorted() {
        if (sorted == null || sortedAt != revision) {
            sorted = sort(stock);
            sortedAt = revision;
        }
        return sorted;
    }

    public static List<Map.Entry<ItemKey, Long>> sort(Map<ItemKey, Long> stock) {
        return stock.entrySet().stream().map(e -> Map.entry(e.getKey(), e.getValue()))
                .sorted(Map.Entry.<ItemKey, Long>comparingByValue().reversed().thenComparing(e -> e.getKey().token())).toList();
    }

    /** Quantité de cet objet, toutes variantes confondues. */
    public long total(net.minecraft.world.item.Item item) {
        if (totals == null || totalsAt != revision) {
            totals = new HashMap<>();
            stock.forEach((k, n) -> totals.merge(k.item(), n, Long::sum));
            totalsAt = revision;
        }
        return totals.getOrDefault(item, 0L);
    }

    public void stockChanged(ItemKey key, long delta) {
        revision++;
        stock.merge(key, delta, Long::sum);
        if (stock.get(key) <= 0) {
            stock.remove(key);
        }
    }

    /** Une recherche faite pour ce bloc, ce robot ou les deux n'a rien donné : la refaire à cet instant seulement. */
    public void postpone(Object who, long until) {
        later.put(who, until);
    }

    public boolean later(Object who, long now) {
        return now < later.getOrDefault(who, 0L);
    }

    /** Ce bloc est-il dans un couloir de cette famille ? Un couloir partagé en a plusieurs. */
    public boolean home(ShelfBlockEntity r, fr.eriniumgroup.skyzer.warehouse.sort.Family f) {
        return aisles().containsKey(r.storeId()) && homes.getOrDefault(f, List.of()).contains(aisles().get(r.storeId()));
    }

    /** L'ordre d'un couloir vaut pour tous ses racks, même posés après ; 0 : comme les autres. */
    public int priority(ShelfBlockEntity r) {
        return priorities().getOrDefault(aisles().getOrDefault(r.storeId(), -1), 0);
    }

    /** Vrai si un joueur a donné un ordre à un couloir au moins. */
    public boolean ranked() {
        return !priorities().isEmpty();
    }

    private Map<Integer, Integer> priorities() {
        if (priorities == null) {
            priorities = new HashMap<>();
            racks.stream().filter(r -> r.priority() != 0 && aisles().containsKey(r.storeId())).forEach(r -> priorities.putIfAbsent(aisles().get(r.storeId()), r.priority()));
        }
        return priorities;
    }

    public void reordered() {
        priorities = null;
        rested.clear();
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

    /** Couloir de chaque bloc de rangement, du plus proche au plus loin du Hub. Même plan, mêmes couloirs. */
    public Map<UUID, Integer> aisles() {
        if (aisles == null) {
            aisles = new HashMap<>();
            Cell from = hubs.stream().flatMap(h -> access(h.storeId()).stream()).map(Access::cell).findFirst().orElse(null);
            if (from != null) {
                List<List<Cell>> all = new ArrayList<>(Aisles.of(rails, Family.values().length));
                Map<List<Cell>, Double> far = new java.util.IdentityHashMap<>();
                all.forEach(a -> far.put(a, a.stream().mapToDouble(c -> seconds(from, c)).min().orElse(0)));
                all.sort(java.util.Comparator.comparingDouble(far::get));
                Map<Cell, Integer> at = new HashMap<>();
                for (int i = 0; i < all.size(); i++) {
                    for (Cell c : all.get(i)) {
                        at.put(c, i);
                    }
                }
                for (ShelfBlockEntity r : racks) {
                    Access a = best(from, r.storeId());
                    if (a != null && at.containsKey(a.cell())) {
                        aisles.put(r.storeId(), at.get(a.cell()));
                    }
                }
            }
        }
        return aisles;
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
