package fr.eriniumgroup.skyzer.warehouse;

import fr.eriniumgroup.skyzer.warehouse.garage.Beacon;
import fr.eriniumgroup.skyzer.warehouse.net.Closures;
import fr.eriniumgroup.skyzer.warehouse.trip.Basket;
import fr.eriniumgroup.skyzer.warehouse.craft.Card;
import fr.eriniumgroup.skyzer.warehouse.craft.Order;
import fr.eriniumgroup.skyzer.warehouse.craft.OutputBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.WorkBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.smart.Planner;
import fr.eriniumgroup.skyzer.warehouse.garage.Duty;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageUpgradeItem;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlock;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.hub.HubBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.journal.Ledger;
import fr.eriniumgroup.skyzer.warehouse.journal.Op;
import fr.eriniumgroup.skyzer.warehouse.journal.OpId;
import fr.eriniumgroup.skyzer.warehouse.net.NetBuilder;
import fr.eriniumgroup.skyzer.warehouse.net.PorterPackets;
import fr.eriniumgroup.skyzer.warehouse.net.PorterTracks;
import fr.eriniumgroup.skyzer.warehouse.net.S2CAlert;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.panel.History;
import fr.eriniumgroup.skyzer.warehouse.screen.WallScreens;
import fr.eriniumgroup.skyzer.warehouse.porter.Motion;
import fr.eriniumgroup.skyzer.warehouse.porter.MotionPlanner;
import fr.eriniumgroup.skyzer.warehouse.porter.Pose;
import fr.eriniumgroup.skyzer.warehouse.porter.SeatEntity;
import fr.eriniumgroup.skyzer.warehouse.porter.Porter;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.Shelf;
import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfItem;
import fr.eriniumgroup.skyzer.warehouse.rail.Cell;
import fr.eriniumgroup.skyzer.warehouse.rail.PorterDoorBlock;
import fr.eriniumgroup.skyzer.warehouse.rail.RailMap;
import fr.eriniumgroup.skyzer.warehouse.sort.Families;
import fr.eriniumgroup.skyzer.warehouse.sort.Family;
import fr.eriniumgroup.skyzer.warehouse.sort.Tidy;
import fr.eriniumgroup.skyzer.warehouse.trip.Stop;
import fr.eriniumgroup.skyzer.warehouse.remote.RegistrarBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.remote.RemoteBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.trip.Trip;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.PacketDistributor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.LongUnaryOperator;
import java.util.stream.Stream;

/**
 * Le cerveau des Entrepôts : quels blocs vont ensemble, quel robot fait quoi, et quand un objet passe d'un bloc à une soute.
 * Tout se décide ici, sur le fil du serveur.
 */
public final class WarehouseService {

    /** Délai entre l'écriture d'un chunk et l'oubli de ses mouvements par le registre : le temps que le disque suive. */
    private static final int PERSIST_DELAY = 1200;
    private static final int RETRY = 60;
    /** Une recherche qui n'a rien donné ne se refait pas avant ce temps, en ticks. */
    private static final int SEARCH_AGAIN = 40;
    /** Ticks entre deux passages d'un Importeur ou d'un Exporteur. */
    private static final int PORT_EVERY = 8;
    /** Le tri attend un serveur à l'aise : au-delà de cette durée de tick, en ms, les robots se reposent. */
    private static final float SORT_TICK = 40;
    /** Ticks entre deux relectures d'un Entrepôt dont les colonnes s'ouvrent et se ferment : une horloge ne fait pas mieux. */
    private static final int PASSAGE_EVERY = 20;
    /** Une porte s'ouvre quand un robot n'en est plus qu'à ce nombre de cases, et reste ouverte ce nombre de ticks pour un joueur. */
    private static final int DOOR_AHEAD = 4, DOOR_HELD = 60;

    /** Ce que la dimension contient de chargé. */
    private static final class Dim {
        final Map<BlockPos, WarehouseBlockEntity> blocks = new HashMap<>();
        final Map<UUID, WarehouseNet> netOf = new HashMap<>();
        List<WarehouseNet> nets = List.of();
        LongSet frontier = LongSets.EMPTY_SET;
        /** Colonnes (x, z) où passe un rail : écarte vite les changements de blocs sans intérêt. */
        final LongOpenHashSet columns = new LongOpenHashSet();
        /** Portes automatiques, et celles qu'un joueur garde ouvertes jusqu'à cet instant. */
        final Map<BlockPos, WarehouseNet> doors = new HashMap<>();
        final Map<BlockPos, Long> heldOpen = new HashMap<>();
        boolean dirty;
        long builtAt;
    }

    private record Persisting(UUID store, Set<OpId> ops, long at) {}

    /** Résultat d'une demande. */
    public record Asked(long count, Component message) {}

    @Nullable private static WarehouseService current;

    private final MinecraftServer server;
    private final WarehouseData data;
    private final Map<ResourceKey<Level>, Dim> dims = new HashMap<>();
    private final Map<UUID, WarehouseBlockEntity> stores = new HashMap<>();
    /** Blocs chargés à qui une coupure a laissé une dette. */
    private final java.util.Set<UUID> debtors = new java.util.HashSet<>();
    private final ArrayDeque<Persisting> persisting = new ArrayDeque<>();
    private final WarehouseOrders orders;
    private final WarehousePlans plans;
    private final WarehouseLinks links;
    private final WarehouseContracts contracts;
    private long versions;

    private WarehouseService(MinecraftServer server) {
        this.server = server;
        this.data = SkyzerData.get(server, "warehouse", WarehouseData::load, WarehouseData::new);
        this.data.clock = this::now;
        this.plans = new WarehousePlans(server);
        this.orders = new WarehouseOrders(this, data, plans);
        this.links = new WarehouseLinks(server, this, data);
        this.contracts = new WarehouseContracts(this, data);
    }

    public static WarehouseService get(MinecraftServer server) {
        if (current == null || current.server != server) {
            current = new WarehouseService(server);
        }
        return current;
    }

    static void recipesChanged() {
        if (current != null) {
            current.plans.forget();
        }
    }

    static void stopped() {
        current = null;
    }

    public long now() {
        return server.overworld() == null ? 0 : server.overworld().getGameTime();
    }

    public Collection<Porter> porters() {
        return data.porters.values();
    }

    @Nullable
    public Porter porter(UUID garage) {
        return data.porters.get(garage);
    }

    public WarehouseLinks links() {
        return links;
    }

    /** Bloc chargé qui porte cet identifiant. */
    @Nullable
    public WarehouseBlockEntity store(UUID id) {
        return stores.get(id);
    }

    public Ledger<ItemKey> ledger() {
        return data.ledger;
    }

    // --- blocs ---

    private Dim dim(Level level) {
        return dims.computeIfAbsent(level.dimension(), k -> new Dim());
    }

    /** Un câble, un rail ou un bloc de l'Entrepôt vient d'être posé ou retiré. */
    public static void changed(Level level, BlockPos pos) {
        if (level instanceof ServerLevel sl) {
            Closures.of(sl).forget(sl, pos);
            get(sl.getServer()).dim(sl).dirty = true;
        }
    }

    /** Le plan de cette dimension sera relu au prochain battement. */
    public boolean stale(Level level) {
        Dim d = dims.get(level.dimension());
        return d != null && (d.dirty || d.nets.stream().anyMatch(n -> n.stale));
    }

    /** Un feu passe au rouge ou au vert : le plan reste le même, les robots engagés vers lui s'arrêtent avant. */
    public static void signalled(Level level, BlockPos pos, boolean red) {
        if (level instanceof ServerLevel sl) {
            WarehouseService service = get(sl.getServer());
            Cell c = WarehouseNet.cell(pos);
            service.dim(sl).nets.stream().filter(n -> n.rails.has(c)).forEach(n -> {
                n.rails.signal(c, red);
                n.garages.stream().map(g -> service.data.porters.get(g.storeId())).filter(java.util.Objects::nonNull).forEach(p -> p.netVersion = -1);
            });
        }
    }

    /** Un bloc quelconque a changé : il peut boucher ou libérer la colonne d'un rail. */
    public void neighbourhood(ServerLevel level, BlockPos pos) {
        Dim d = dims.get(level.dimension());
        if (d == null || d.dirty || !d.columns.contains(BlockPos.asLong(pos.getX(), 0, pos.getZ()))) {
            return;
        }
        d.nets.stream().filter(n -> !n.stale && n.passageChanged(level, pos)).forEach(n -> n.stale = true);
    }

    public void chunkLoaded(ServerLevel level, long chunk) {
        Dim d = dims.get(level.dimension());
        if (d != null && d.frontier.contains(chunk)) {
            d.dirty = true;
        }
    }

    public void loaded(WarehouseBlockEntity be) {
        WarehouseBlockEntity twin = stores.get(be.storeId());
        if (twin != null && twin != be && !twin.isRemoved()) {
            be.renewId();
        }
        stores.put(be.storeId(), be);
        Dim d = dim(be.getLevel());
        d.blocks.put(be.getBlockPos(), be);
        d.dirty = true;
        reconcile(be);
        if (be instanceof RemoteBlockEntity r) {
            links.known(r);
        }
        if (!be.debts().isEmpty()) {
            debtors.add(be.storeId());
        }
        if (be instanceof GarageBlockEntity g && !data.porters.containsKey(be.storeId())) {
            Direction front = g.getBlockState().getValue(GarageBlock.FACING);
            data.porters.put(g.storeId(), new Porter(g.storeId(), g.getLevel().dimension(), WarehouseNet.cell(g.getBlockPos()),
                    MotionPlanner.yaw(front.get2DDataValue())));
            data.setDirty();
        }
    }

    /** Après un arrêt brutal, remet le bloc d'accord avec le registre des robots. */
    private void reconcile(WarehouseBlockEntity be) {
        for (Op<ItemKey> op : data.ledger.orphans(be.log())) {
            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] Warehouse: undoing {} x{} at {} (the robots never knew)", op.key(), op.delta(), be.getBlockPos());
            long left = be.revert(op);
            if (op.delta() < 0) {
                be.keep(op.key(), left);
            } else if (left > 0) {
                SkyzerBeyond.LOGGER.warn("[skyzer_beyond] Warehouse: {} x{} already gone from {}", op.key(), left, be.getBlockPos());
                be.owe(op.key(), left); // le rack les a repris : les faire tomber ici les doublerait
            }
        }
        for (Op<ItemKey> op : data.ledger.missing(be.storeId(), be.log())) {
            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] Warehouse: replaying {} x{} at {} (the block was older)", op.key(), op.delta(), be.getBlockPos());
            long left = be.apply(op);
            if (op.delta() > 0) {
                be.keep(op.key(), left);
            } else if (left > 0) {
                be.owe(op.key(), left); // le robot les a, et leur source ne sait pas encore qu'ils sont partis
            }
        }
    }

    /** Le bloc disparaît : ce qu'il gardait à part tombe avec le reste. */
    private void spill(WarehouseBlockEntity be, ItemKey key, long n) {
        if (DropItem.is(key)) {
            return;
        }
        for (long left = n; left > 0; left -= key.maxStack()) {
            Block.popResource(be.getLevel(), be.getBlockPos(), key.stack(left));
        }
    }

    public void unloaded(WarehouseBlockEntity be) {
        forget(be);
    }

    private void forget(WarehouseBlockEntity be) {
        stores.remove(be.storeId(), be);
        Dim d = dim(be.getLevel());
        d.blocks.remove(be.getBlockPos(), be);
        d.netOf.remove(be.storeId());
        d.dirty = true;
    }

    public void destroyed(WarehouseBlockEntity be) {
        be.kept().forEach((k, n) -> spill(be, k, n));
        orders.moved(be, net(be));
        links.gone(be);
        contracts.gone(be.storeId());
        forget(be);
        if (data.ledger.dropStore(be.storeId())) {
            data.setDirty();
        }
        if (be instanceof GarageBlockEntity g) {
            g.leaveCargo(takeCargo(g.storeId()));
            data.porters.remove(g.storeId());
            data.setDirty();
        }
        for (Trip t : trips()) {
            for (Stop s : List.copyOf(t.stops)) {
                if (s.store().equals(be.storeId())) {
                    t.stops.remove(s);
                    if (s.take()) {
                        t.reducePuts(s.key(), s.count());
                    }
                    data.setDirty();
                }
            }
            t.dropIfAimless();
        }
        data.queue.removeIf(t -> t.stops.isEmpty());
    }

    /** Retire et rend la charge d'un robot : elle part avec son Garage. */
    public Map<ItemKey, Long> takeCargo(UUID garage) {
        Porter p = data.porters.get(garage);
        if (p == null) {
            return Map.of();
        }
        Map<ItemKey, Long> m = new LinkedHashMap<>(p.cargo);
        p.cargo.clear();
        p.trip = null;
        p.target = null;
        data.setDirty();
        return m;
    }

    @Nullable
    public WarehouseNet net(WarehouseBlockEntity be) {
        Dim d = be.getLevel() == null ? null : dims.get(be.getLevel().dimension());
        return d == null ? null : d.netOf.get(be.storeId());
    }

    public void stockChanged(WarehouseBlockEntity be, ItemKey key, long delta) {
        WarehouseNet n = net(be);
        if (n != null) {
            n.stockChanged(key, delta);
        }
    }

    /** Un chunk vient d'être écrit : ses blocs y sont avec les mouvements déjà appliqués. */
    public void chunkSaved(LevelChunk chunk) {
        if (stores.isEmpty()) {
            return;
        }
        for (BlockEntity be : chunk.getBlockEntities().values()) {
            if (be instanceof WarehouseBlockEntity w && !w.log().ids().isEmpty()) {
                persisting.add(new Persisting(w.storeId(), w.log().ids(), now() + PERSIST_DELAY));
            }
        }
    }

    // --- réservations ---

    public List<Trip> trips() {
        return Stream.concat(data.queue.stream(), data.porters.values().stream().map(p -> p.trip).filter(java.util.Objects::nonNull)).toList();
    }

    /** Promis à une tournée qui viendra le prendre dans ce bloc. */
    private Map<ItemKey, Long> leaving(UUID store) {
        return booked(store, true);
    }

    /** Une fabrication demandée par ce joueur serait refusée pour l'instant. */
    boolean busy(UUID player) {
        return orders.busy(player);
    }

    public Map<ItemKey, Long> coming(UUID store) {
        return booked(store, false);
    }

    private Map<ItemKey, Long> booked(UUID store, boolean take) {
        Map<ItemKey, Long> m = new LinkedHashMap<>();
        for (Trip t : trips()) {
            for (Stop s : t.stops) {
                if (s.take() == take && s.store().equals(store)) {
                    m.merge(s.key(), s.count(), Long::sum);
                }
            }
        }
        return m;
    }

    /** Tout ce qui est promis à une tournée, par type. */
    public Map<ItemKey, Long> promised(WarehouseNet net) {
        Map<ShelfBlockEntity, Map<ItemKey, Long>> out = new LinkedHashMap<>();
        for (Trip t : trips()) {
            for (Stop s : t.stops) {
                if (s.take() && net.stores.get(s.store()) instanceof ShelfBlockEntity r) {
                    out.computeIfAbsent(r, k -> new HashMap<>()).merge(s.key(), s.count(), Long::sum);
                }
            }
        }
        Map<ItemKey, Long> m = new HashMap<>();
        out.forEach((r, taken) -> {
            // dans un compacteur, un lingot promis en est neuf de moins en pépites
            Set<ItemKey> forms = new java.util.HashSet<>();
            r.shelf().each((k, n) -> forms.add(k));
            forms.forEach(k -> m.merge(k, r.shelf().count(k) - Math.max(0, r.shelf().free(k, taken)), Long::sum));
        });
        m.values().removeIf(n -> n <= 0);
        return m;
    }

    /** Racks tels qu'ils seront une fois arrivé ce qui est en route : on n'y promet pas deux fois la même place. */
    final class Room {
        private final WarehouseNet net;
        private final Map<UUID, Shelf<ItemKey>> future = new HashMap<>();
        private final Map<UUID, Map<ItemKey, Long>> coming = new HashMap<>(), leaving = new HashMap<>(), swapped = new HashMap<>();
        private final List<ShelfBlockEntity> near;

        /** @param by robot qui rangera : il laisse les racks réservés à d'autres ; {@code null} : tous les racks */
        Room(WarehouseNet net, Cell from, @Nullable Porter by) {
            this.net = net;
            for (Trip t : trips()) {
                for (Stop s : t.stops) {
                    (s.take() ? leaving : coming).computeIfAbsent(s.store(), k -> new LinkedHashMap<>()).merge(s.key(), s.count(), Long::sum);
                    if (s.take() && t.kind == Trip.Kind.SORT) {
                        swapped.computeIfAbsent(s.store(), k -> new LinkedHashMap<>()).merge(s.key(), s.count(), Long::sum);
                    }
                }
            }
            Map<UUID, Double> cost = new HashMap<>();
            for (ShelfBlockEntity r : net.racks) {
                WarehouseNet.Access a = net.best(from, r.storeId());
                if (a != null && (by == null || has(crew(crew(net.garages, d -> d.does(Trip.Kind.STORE)), d -> d.covers(cells(net, r.storeId()))), by))) {
                    cost.put(r.storeId(), net.cost(from, a));
                }
            }
            this.near = net.racks.stream().filter(r -> cost.containsKey(r.storeId())).sorted(Comparator.comparingDouble(r -> cost.get(r.storeId()))).toList();
        }

        private Shelf<ItemKey> of(ShelfBlockEntity r) {
            return future.computeIfAbsent(r.storeId(), k -> {
                Shelf<ItemKey> s = r.shelf().copy();
                // le tri échange deux cases : celle qui se vide attend déjà l'autre objet
                swapped.getOrDefault(k, Map.of()).forEach(s::extract);
                coming.getOrDefault(k, Map.of()).forEach(s::insert);
                return s;
            });
        }

        /** Promis ou attendu ici : le tri n'y touche pas. */
        private boolean busy(ShelfBlockEntity r, ItemKey key) {
            return leaving.getOrDefault(r.storeId(), Map.of()).containsKey(key) || coming.getOrDefault(r.storeId(), Map.of()).containsKey(key);
        }

        /** Où ranger, dans l'ordre donné aux couloirs : avec le même objet, puis où il est attendu, puis dans le couloir de sa famille, puis au plus proche. */
        List<Stop> place(ItemKey key, long n) {
            List<Stop> out = new ArrayList<>();
            if (ShelfItem.hasContent(key.stack(1))) {
                return out; // pas de rack plein dans un rack
            }
            long left = n;
            Family family = Families.of(key);
            boolean ranked = net.ranked();
            if (ranked) {
                left = fill(out, key, left, (r, s) -> s.wants(key)); // une case réservée passe avant l'ordre des couloirs
            }
            for (int rank = ranked ? 1 : 0; rank >= (ranked ? -1 : 0); rank--) {
                int now = rank;
                left = fill(out, key, left, (r, s) -> net.priority(r) == now && s.holds(key));
                left = fill(out, key, left, (r, s) -> net.priority(r) == now && s.wants(key));
                left = fill(out, key, left, (r, s) -> net.priority(r) == now && r.family() == family);
                left = fill(out, key, left, (r, s) -> net.priority(r) == now);
            }
            return out;
        }

        private long fill(List<Stop> out, ItemKey key, long n, BiPredicate<ShelfBlockEntity, Shelf<ItemKey>> which) {
            long left = n;
            for (ShelfBlockEntity r : near) {
                if (left == 0) {
                    break;
                }
                Shelf<ItemKey> s = of(r);
                long got = which.test(r, s) ? s.insert(key, left) : 0;
                if (got > 0) {
                    out.add(new Stop(r.storeId(), key, got, false));
                    left -= got;
                }
            }
            return left;
        }
    }

    /** Tous les racks, au plus près de cette case. */
    Room room(WarehouseNet net, Cell from) {
        return new Room(net, from, null);
    }

    // --- main du joueur sur la façade ---

    /** Ce que la main peut poser là maintenant. */
    public long handRoom(ShelfBlockEntity r, int slot, ItemKey key, long n) {
        Shelf<ItemKey> future = r.shelf().copy();
        Map<ItemKey, Long> coming = coming(r.storeId());
        // la main ne prend pas la place promise à un robot : le plus grand dépôt après lequel ce qui arrive entre autant qu'avant
        Shelf<ItemKey> alone = future.copy();
        Map<ItemKey, Long> fits = new HashMap<>();
        coming.forEach((k, c) -> fits.put(k, alone.insert(k, c)));
        long low = 0, high = r.tryHand(future.copy(), slot, key, n);
        while (low < high) {
            long mid = (low + high + 1) / 2;
            Shelf<ItemKey> s = future.copy();
            r.tryHand(s, slot, key, mid);
            if (coming.entrySet().stream().allMatch(e -> s.insert(e.getKey(), e.getValue()) >= fits.get(e.getKey()))) {
                low = mid;
            } else {
                high = mid - 1;
            }
        }
        return low;
    }

    public long handInsert(ShelfBlockEntity r, int slot, ItemKey key, long n) {
        long fits = handRoom(r, slot, key, n);
        return fits == 0 ? 0 : r.handInsert(slot, key, fits);
    }

    /** Ce que la main peut prendre là maintenant : rien de ce qui est promis à un robot. */
    public long handFree(ShelfBlockEntity r, ItemKey key) {
        return Math.max(0, r.shelf().free(key, leaving(r.storeId())));
    }

    public long handExtract(ShelfBlockEntity r, int slot, long n) {
        ItemKey key = r.handKey(slot);
        if (key == null) {
            return 0;
        }
        long free = handFree(r, key);
        return free == 0 ? 0 : r.handExtract(slot, Math.min(n, free));
    }

    // --- demandes ---

    /** Demande {@code n} objets au Hub, au nom du joueur. Le stock est promis tout de suite. */
    public Asked ask(ServerPlayer player, HubBlockEntity hub, ItemKey key, long n) {
        Asked a = bring(player.getUUID(), player.getGameProfile().getName(), hub, null, key, n, want -> hub.room(key, want, coming(hub.storeId())));
        if (a.count() > 0) {
            hub.asked(Families.of(key));
        }
        return a;
    }

    /** Tout un panier en une seule tournée. Ce qui manque n'empêche pas le reste de venir. */
    public Asked ask(ServerPlayer player, HubBlockEntity hub, Map<ItemKey, Long> basket) {
        if (basket.size() == 1) {
            Map.Entry<ItemKey, Long> e = basket.entrySet().iterator().next();
            return ask(player, hub, e.getKey(), e.getValue());
        }
        Map<ItemKey, Long> coming = new HashMap<>(coming(hub.storeId())), got = new java.util.LinkedHashMap<>();
        List<Stop> takes = new ArrayList<>(), puts = new ArrayList<>();
        WarehouseNet net = net(hub);
        if (net == null || net.garages.isEmpty() || net.access(hub.storeId()).isEmpty()) {
            return new Asked(0, Texts.tr("warehouse.status." + hub.status().id()));
        }
        Map<ItemKey, Long> promised = promised(net);
        boolean full = false;
        for (Map.Entry<ItemKey, Long> e : basket.entrySet()) {
            ItemKey k = e.getKey();
            long free = DropItem.is(k) ? 0 : net.stock().getOrDefault(k, 0L) - promised.getOrDefault(k, 0L), fits = free <= 0 ? 0 : hub.room(k, Math.min(e.getValue(), free), coming);
            full |= free > 0 && fits <= 0;
            List<Stop> from = fits <= 0 ? List.of() : gather(net, net.access(hub.storeId()).get(0).cell(), k, fits, takes);
            long n = from.stream().mapToLong(Stop::count).sum();
            if (n > 0) {
                takes.addAll(from);
                puts.add(new Stop(hub.storeId(), k, n, false));
                coming.merge(k, n, Long::sum);
                got.put(k, n);
            }
        }
        if (got.isEmpty()) {
            return new Asked(0, Texts.tr(full ? "warehouse.hub.full" : "warehouse.hub.none"));
        }
        takes.addAll(puts);
        Map.Entry<ItemKey, Long> first = got.entrySet().iterator().next();
        Trip t = new Trip(UUID.randomUUID(), Trip.Kind.FETCH, player.getUUID(), player.getGameProfile().getName(), first.getKey(), first.getValue(), takes);
        t.basket = got.size() > 1 ? got : Map.of();
        data.queue.add(t);
        data.setDirty();
        hub.asked(Families.of(first.getKey()));
        return new Asked(got.values().stream().mapToLong(Long::longValue).sum(), got.equals(basket) ? Texts.tr("warehouse.hub.sent") : Texts.tr(full ? "warehouse.basket.full" : "warehouse.basket.partial"));
    }

    // --- paniers enregistrés ---

    public List<Basket> baskets(UUID player) {
        return List.copyOf(data.baskets.getOrDefault(player, List.of()));
    }

    /** Garde ce panier ; le même nom remplace l'ancien. Faux s'il y en a déjà trop. */
    public boolean keep(UUID player, Basket b) {
        List<Basket> mine = data.baskets.computeIfAbsent(player, k -> new ArrayList<>());
        int at = java.util.stream.IntStream.range(0, mine.size()).filter(i -> mine.get(i).name().equalsIgnoreCase(b.name())).findFirst().orElse(-1);
        if (at < 0 && mine.size() >= Basket.MAX) {
            return false;
        }
        if (at < 0) {
            mine.add(b);
        } else {
            mine.set(at, b);
        }
        data.setDirty();
        return true;
    }

    public void drop(UUID player, String basket) {
        if (data.baskets.getOrDefault(player, new ArrayList<>()).removeIf(b -> b.name().equals(basket))) {
            data.setDirty();
        }
    }

    /** Demande au Terminal de dépôt des objets pour un Contrat. */
    Asked contract(ServerPlayer player, OutputBlockEntity out, UUID contract, ItemKey key, long n) {
        int before = data.queue.size();
        Asked a = bring(player.getUUID(), player.getGameProfile().getName(), out, null, key, n, want -> out.room(key, want, coming(out.storeId())));
        if (data.queue.size() > before) {
            data.queue.get(data.queue.size() - 1).contract = contract;
        }
        return a;
    }

    MinecraftServer server() {
        return server;
    }

    List<WarehouseNet> nets() {
        return dims.values().stream().flatMap(d -> d.nets.stream()).toList();
    }

    /** Exemplaires de cet objet dans les Entrepôts chargés que ce joueur a le droit de voir. */
    public long mine(ServerPlayer p, net.minecraft.world.item.Item item) {
        return nets().stream().filter(n -> n.total(item) > 0 && n.stores.values().stream().findFirst().filter(be -> WarehouseAccess.may(p, be, WarehouseRight.SEE)).isPresent())
                .mapToLong(n -> n.total(item)).sum();
    }

    public WarehouseContracts contracts() {
        return contracts;
    }

    /** Demande {@code n} objets au quai d'un Terminal d'enregistrement, pour un Terminal distant. */
    /** @param who {@code null} : un remboursement après une coupure, que personne n'a demandé */
    Asked send(@Nullable UUID who, String name, RegistrarBlockEntity at, UUID remote, ItemKey key, long n) {
        return bring(who, name, at, remote, key, n, want -> at.departureRoom(key, want, coming(at.storeId())));
    }

    private Asked bring(@Nullable UUID who, String name, WarehouseBlockEntity hub, @Nullable UUID remote, ItemKey key, long n, LongUnaryOperator room) {
        WarehouseNet net = net(hub);
        if (DropItem.is(key)) {
            return new Asked(0, Texts.tr("warehouse.tank.bucket"));
        }
        if (net == null || net.garages.isEmpty() || net.access(hub.storeId()).isEmpty()) {
            return new Asked(0, Texts.tr("warehouse.status." + hub.status().id()));
        }
        long free = net.stock().getOrDefault(key, 0L) - promised(net).getOrDefault(key, 0L);
        if (free <= 0) {
            return new Asked(0, Texts.tr("warehouse.hub.none"));
        }
        long count = room.applyAsLong(Math.min(n, free));
        if (count <= 0) {
            return new Asked(0, Texts.tr("warehouse.hub.full"));
        }
        List<Stop> stops = gather(net, net.access(hub.storeId()).get(0).cell(), key, count, List.of());
        long got = stops.stream().mapToLong(Stop::count).sum();
        if (got <= 0) {
            return new Asked(0, Texts.tr("warehouse.hub.unreachable"));
        }
        stops.add(new Stop(hub.storeId(), key, got, false));
        Trip t = who == null ? Trip.own(Trip.Kind.FETCH, stops) : new Trip(UUID.randomUUID(), Trip.Kind.FETCH, who, name, key, got, stops);
        t.remote = remote;
        data.queue.add(t);
        data.setDirty();
        return new Asked(got, got < n ? Texts.tr("warehouse.hub.partial", got) : Texts.tr("warehouse.hub.sent"));
    }

    /** Ce qui est promis dans ce bloc, avec les arrêts d'une tournée qu'on prépare. */
    private Map<ItemKey, Long> leaving(UUID store, List<Stop> planned) {
        Map<ItemKey, Long> m = leaving(store);
        planned.stream().filter(s -> s.take() && s.store().equals(store)).forEach(s -> m.merge(s.key(), s.count(), Long::sum));
        return m;
    }

    /** Ce qui reste libre de cet objet. Dans un compacteur, prendre des lingots enlève aussi des blocs. */
    long spare(WarehouseNet net, ItemKey key, List<Stop> planned) {
        return net.racks.stream().filter(r -> r.shelf().count(key) > 0).mapToLong(r -> Math.max(0, r.shelf().free(key, leaving(r.storeId(), planned)))).sum();
    }

    /**
     * Où prendre cet objet, au plus près de cette case ; moins que demandé si les racks n'ont plus tout.
     *
     * @param planned arrêts déjà prévus pour la même tournée
     */
    List<Stop> gather(WarehouseNet net, Cell from, ItemKey key, long count, List<Stop> planned) {
        List<ShelfBlockEntity> holders = net.racks.stream().filter(r -> r.shelf().count(key) > 0 && net.best(from, r.storeId()) != null)
                .sorted(Comparator.comparingDouble(r -> net.cost(from, net.best(from, r.storeId())))).toList();
        List<Stop> stops = new ArrayList<>();
        long left = count;
        for (ShelfBlockEntity r : holders) {
            long take = Math.min(left, r.shelf().free(key, leaving(r.storeId(), planned)));
            if (take > 0) {
                stops.add(new Stop(r.storeId(), key, take, true));
                left -= take;
            }
            if (left == 0) {
                break;
            }
        }
        return stops;
    }

    // --- fabrications ---

    /** Demande de fabriquer au moins {@code wanted} résultats de cette carte, depuis ce bloc. */
    public Asked order(ServerPlayer player, WarehouseBlockEntity from, Card<ItemKey> card, long wanted) {
        return orders.order(player, from, card, wanted);
    }

    /** Cherche comment en fabriquer {@code n} de plus, sans rien lancer. */
    public CompletableFuture<Planner.Plan<ItemKey>> plan(WarehouseNet net, ItemKey key, long n) {
        return plans.plan(net, key, n, free(net), orders.banned(net));
    }

    /** Le carnet de recettes de ce serveur. */
    public WarehousePlans plans() {
        return plans;
    }

    /** Voir {@link WarehousePlans#machineFor}. */
    @Nullable
    public String machineFor(WarehouseNet net, ItemKey key) {
        return plans.machineFor(net, key);
    }

    /** Fabrique {@code n} de cet objet par le chemin que l'Entrepôt trouve ; répond quand le calcul est fini. */
    public CompletableFuture<Asked> make(ServerPlayer player, WarehouseBlockEntity from, ItemKey key, long n) {
        return make(player.getUUID(), player.getGameProfile().getName(), from, key, n);
    }

    public CompletableFuture<Asked> make(UUID who, String name, WarehouseBlockEntity from, ItemKey key, long n) {
        return orders.make(who, name, from, key, n);
    }

    /** Ce qui n'est promis à personne. */
    Map<ItemKey, Long> free(WarehouseNet net) {
        Map<ItemKey, Long> m = new HashMap<>(net.stock());
        promised(net).forEach((k, n) -> m.computeIfPresent(k, (x, had) -> had > n ? had - n : null));
        return m;
    }

    public List<Rule> rules(WarehouseNet net) {
        return orders.rules(net);
    }

    /** Garde toujours {@code min} de cet objet (0 : non), ou interdit de le prendre pour fabriquer ; faux s'il y a trop de règles. */
    public boolean rule(ServerPlayer player, WarehouseBlockEntity from, ItemKey key, long min, boolean banned) {
        return rule(player, from, key, min, 0, banned);
    }

    /** @param batch combien en refaire au moins à chaque fois ; 0 : juste ce qui manque */
    public boolean rule(ServerPlayer player, WarehouseBlockEntity from, ItemKey key, long min, long batch, boolean banned) {
        return orders.rule(player, from, key, min, batch, banned);
    }

    /** Garde cet objet en favori, à refaire par {@code again} (0 : l'oublie) ; faux s'il y a trop de réglages. */
    public boolean favourite(ServerPlayer player, WarehouseBlockEntity from, ItemKey key, long again) {
        return orders.favourite(player, from, key, again);
    }

    /** Fabrications arrêtées par une panne. */
    public long stuck(WarehouseNet net) {
        return orders.of(net).stream().filter(o -> !o.cancelled && !o.paused && o.cause.alarming()).map(o -> o.group == null ? o.id : o.group).distinct().count();
    }

    public List<Order> orders(WarehouseNet net) {
        return orders.of(net);
    }

    public boolean cancelOrder(WarehouseNet net, UUID id) {
        return orders.cancel(net, id);
    }

    public boolean pauseOrder(WarehouseNet net, UUID id, boolean on) {
        return orders.pause(net, id, on);
    }

    public boolean orderFirst(WarehouseNet net, UUID id) {
        return orders.first(net, id);
    }

    /** Relance une commande bloquée sans attendre le prochain essai. */
    public boolean retryOrder(WarehouseNet net, UUID id) {
        return orders.retry(net, id);
    }

    /** Ingrédients libres pour cette carte. */
    public Map<ItemKey, Long> ingredients(WarehouseNet net, Card<ItemKey> card) {
        return orders.stock(net, card);
    }

    /** Annule une demande. Le robot déjà parti ramène aux racks ce qu'il a pris. */
    public boolean cancel(UUID trip, UUID player) {
        boolean done = data.queue.removeIf(t -> t.id.equals(trip) && player.equals(t.player));
        for (Porter p : data.porters.values()) {
            if (p.trip != null && p.trip.id.equals(trip) && player.equals(p.trip.player)) {
                drop(p);
                done = true;
            }
        }
        if (done) {
            data.setDirty();
        }
        return done;
    }

    /** Il laisse sa tournée : ce qu'il porte se range comme une charge restée dans la soute. */
    private static void drop(Porter p) {
        p.trip = null;
        p.target = null;
        p.blockedSince = 0;
        p.retryAt = 0;
    }

    /** Un joueur attend, mais le trajet est coupé ou le bac plein depuis trop longtemps : retour aux racks. */
    private boolean givesUp(Porter p, long now) {
        if (p.trip.kind != Trip.Kind.FETCH) {
            return false;
        }
        if (p.blockedSince == 0) {
            p.blockedSince = now;
        }
        if (now - p.blockedSince < WarehouseConfig.blockedTicks()) {
            return false;
        }
        Trip t = p.trip;
        if (t.player != null && t.wanted != null) {
            alert(t.player, false, Texts.tr("warehouse.alert.returned"), Texts.tr("warehouse.problem." + p.problem.name().toLowerCase(java.util.Locale.ROOT)), t.wanted.stack(1));
        }
        drop(p);
        data.setDirty();
        return true;
    }

    /** Un robot est-il déjà parti la faire ? */
    public boolean busy(Trip t) {
        return !data.queue.contains(t);
    }

    /** Demandes d'un Entrepôt, celle en cours d'abord. */
    public List<Trip> requests(WarehouseNet net) {
        List<Trip> out = new ArrayList<>();
        for (Trip t : Stream.concat(data.porters.values().stream().map(p -> p.trip).filter(java.util.Objects::nonNull), data.queue.stream()).toList()) {
            if (t.kind == Trip.Kind.FETCH && t.stops.stream().anyMatch(s -> net.stores.containsKey(s.store()))) {
                out.add(t);
            }
        }
        return out;
    }

    /** Attente estimée de chaque tournée de cet Entrepôt, en secondes ; négative si un arrêt n'est pas joignable. */
    public Map<Trip, Double> waits(WarehouseNet net) {
        Map<Trip, Double> out = new java.util.IdentityHashMap<>();
        Map<Porter, Double> free = new LinkedHashMap<>();
        for (GarageBlockEntity g : net.garages) {
            Porter p = data.porters.get(g.storeId());
            double s = p.trip == null ? 0 : estimate(net, p.trip, p.cell(), p.slow);
            if (p.trip != null) {
                out.put(p.trip, s);
            }
            free.put(p, s < 0 ? Double.POSITIVE_INFINITY : s);
        }
        for (Trip t : data.queue) {
            if (!free.isEmpty() && t.stops.stream().anyMatch(s -> net.stores.containsKey(s.store()))) {
                Porter p = java.util.Collections.min(free.entrySet(), Map.Entry.comparingByValue()).getKey();
                double s = estimate(net, t, p.cell(), p.slow);
                boolean known = s >= 0 && !Double.isInfinite(free.get(p));
                out.put(t, known ? free.merge(p, s, Double::sum) : -1);
            }
        }
        return out;
    }

    /** Attente estimée d'une tournée depuis cette case, en secondes. */
    private double estimate(WarehouseNet net, Trip t, Cell from, boolean slow) {
        double s = 0;
        Cell at = from;
        List<Stop> left = new ArrayList<>(t.stops);
        while (!left.isEmpty()) {
            Stop next = nearest(net, at, left);
            if (next == null) {
                return -1;
            }
            WarehouseNet.Access a = net.best(at, next.store());
            s += net.cost(at, a) + 1.5;
            at = a.cell();
            left.remove(next);
        }
        return s * (slow ? WarehouseConfig.slowFactor() : 1);
    }

    /** Arrêt le plus proche : tout prendre avant de poser. */
    @Nullable
    private static Stop nearest(WarehouseNet net, Cell from, List<Stop> stops) {
        boolean taking = stops.stream().anyMatch(Stop::take);
        Stop best = null;
        double cost = Double.POSITIVE_INFINITY;
        for (Stop s : stops) {
            WarehouseNet.Access a = s.take() == taking ? net.best(from, s.store()) : null;
            if (a != null && net.cost(from, a) < cost) {
                cost = net.cost(from, a);
                best = s;
            }
        }
        return best;
    }

    // --- battement ---

    public void tick() {
        long now = now();
        isolated("networks", () -> refresh(now));
        for (Porter p : List.copyOf(data.porters.values())) {
            isolated(p.id, () -> step(p, now));
        }
        for (Map.Entry<ResourceKey<Level>, Dim> e : dims.entrySet()) {
            if (now % 2 == 0) {
                isolated("doors", () -> doors(server.getLevel(e.getKey()), e.getValue(), now));
            }
            for (WarehouseNet n : List.copyOf(e.getValue().nets)) {
                beat(n, now);
            }
        }
        isolated("hello", () -> greet(now));
        isolated("links", () -> links.tick(now, dims.values().stream().flatMap(d -> d.nets.stream()).toList(), stores.values().stream()));
        isolated("contracts", () -> contracts.tick(now));
        isolated("tracks", () -> PorterTracks.tick(server, data.porters.values(), id -> stores.get(id) instanceof GarageBlockEntity g ? g.owner() : null, now));
        isolated("screens", () -> WallScreens.tick(server, stores.values().stream(), now));
        if (now % 200 == 0) {
            broken.values().removeIf(until -> now > until + 2 * FAULT_PAUSE); // plus personne ne l'essaie : il a disparu
        }
    }

    /** Un Entrepôt, à cet instant : ses ports, ses fabrications, ses croisements. */
    private void beat(WarehouseNet n, long now) {
        if (now % 2 == 0) {
            n.ports.stream().filter(b -> Math.floorMod(b.getBlockPos().hashCode() + now / 2, PORT_EVERY / 2) == 0).forEach(b -> isolated(b, () -> work(n, b)));
        }
        isolated(n, () -> {
            orders.tick(n, now);
            if (now % 5 == 0) {
                untangle(n, now);
            }
            if (now % 40 == 0) {
                beacons(n);
            }
            if (now % 200 == 0) {
                n.hubs.forEach(h -> forgotten(n, h, now));
                crowding(n);
            }
        });
    }

    /** Mis de côté après une erreur, puis réessayé : une machine d'un autre mod ne doit arrêter que le bloc qui lui parle. */
    private static final int FAULT_PAUSE = 1200;
    /** Bloc, robot, Entrepôt ou étape en erreur, et quand le réessayer. */
    private final Map<Object, Long> broken = new HashMap<>();

    void isolated(Object what, Runnable work) {
        Long until = broken.get(what);
        if (until != null && now() < until) {
            return;
        }
        try {
            work.run();
            if (until != null) {
                broken.remove(what);
                fault(what, false);
            }
        } catch (RuntimeException | LinkageError ex) {
            if (until == null) {
                SkyzerBeyond.LOGGER.error("[skyzer_beyond] Warehouse: {} failed, retrying every {} s",
                        what instanceof WarehouseBlockEntity be ? be.getBlockState().getBlock().getDescriptionId() + " at " + be.getBlockPos().toShortString() : what, FAULT_PAUSE / 20, ex);
            }
            broken.put(what, now() + FAULT_PAUSE);
            fault(what, true);
        }
    }

    private static void fault(Object what, boolean on) {
        if (what instanceof WarehouseBlockEntity be) {
            be.setFaulty(on);
        }
    }

    private void refresh(long now) {
        for (Map.Entry<ResourceKey<Level>, Dim> e : dims.entrySet()) {
            Dim d = e.getValue();
            // les limites des Domaines bougent sans prévenir : relu toutes les 30 s
            if ((d.dirty && now != d.builtAt || now - d.builtAt >= 600) && !(d.blocks.isEmpty() && d.nets.isEmpty())) {
                ServerLevel level = server.getLevel(e.getKey());
                if (level != null) {
                    rebuild(level, d, now);
                }
            }
            for (WarehouseNet n : List.copyOf(d.nets)) {
                if (n.stale && now - n.builtAt >= PASSAGE_EVERY && server.getLevel(e.getKey()) != null) {
                    rebuild(server.getLevel(e.getKey()), d, n, now);
                }
            }
        }
        while (!persisting.isEmpty() && persisting.peek().at() <= now) {
            Persisting p = persisting.poll();
            if (data.ledger.persisted(p.store(), p.ops())) {
                data.setDirty();
            }
        }
        if (now % 100 == 0) {
            for (WarehouseBlockEntity be : stores.values()) {
                isolated(be, () -> {
                    be.stow();
                    if (be.log().prune(data.ledger)) {
                        be.setChanged();
                    }
                });
            }
        }
    }

    private void greet(long now) {
        arriving.entrySet().removeIf(e -> {
            ServerPlayer p = online(e.getKey());
            if (p != null && (now < e.getValue() || !fr.eriniumgroup.skyzer.core.network.Guard.realPlayer(p))) {
                return false;
            }
            if (p != null) {
                hello(p, System.currentTimeMillis());
            }
            return true;
        });
    }

    private void rebuild(ServerLevel level, Dim d, long now) {
        d.dirty = false;
        d.builtAt = now;
        d.blocks.values().removeIf(BlockEntity::isRemoved);
        NetBuilder.Result r = NetBuilder.build(level, ++versions, List.copyOf(d.blocks.values()));
        d.nets = r.nets();
        d.frontier = r.frontier();
        d.netOf.clear();
        d.columns.clear();
        d.doors.keySet().forEach(pos -> d.heldOpen.putIfAbsent(pos, now)); // une porte qui sort du réseau se referme
        d.doors.clear();
        r.nets().forEach(n -> install(level, d, n, now));
    }

    /** Relit un seul Entrepôt ; les robots des autres ne perdent rien. */
    private void rebuild(ServerLevel level, Dim d, WarehouseNet old, long now) {
        NetBuilder.Result r = NetBuilder.build(level, ++versions, d.blocks.values(), old.stores.values().stream().filter(be -> !be.isRemoved()).limit(1).toList());
        if (r.nets().size() != 1 || !r.nets().get(0).stores.keySet().equals(old.stores.keySet())) {
            d.dirty = true; // coupé en deux, ou relié à un autre entre-temps
            return;
        }
        WarehouseNet n = r.nets().get(0);
        List<WarehouseNet> nets = new ArrayList<>(d.nets);
        nets.set(nets.indexOf(old), n);
        d.nets = nets;
        LongSet frontier = new LongOpenHashSet(d.frontier);
        frontier.addAll(r.frontier());
        d.frontier = frontier;
        d.doors.entrySet().removeIf(e -> {
            if (e.getValue() == old) {
                d.heldOpen.putIfAbsent(e.getKey(), now);
            }
            return e.getValue() == old;
        });
        install(level, d, n, now);
    }

    private void install(ServerLevel level, Dim d, WarehouseNet n, long now) {
        n.builtAt = now;
        n.garages.forEach(g -> n.traffic.put(g.storeId(), WarehouseNet.cell(g.getBlockPos()), data.porters.get(g.storeId()).cell()));
        // un robot dont le Garage est déchargé ne bouge pas, mais il occupe sa case
        data.porters.values().stream().filter(p -> p.dim.equals(level.dimension()) && n.rails.has(p.cell())).forEach(p -> {
            n.traffic.hold(p.id, p.path);
            // après un redémarrage, ou quand un rail plat devient une pente sous lui
            if (now >= p.motion.end() && Math.abs(p.motion.last().y() - n.rails.floor(p.cell())) > 0.01) {
                Pose at = p.motion.last();
                p.start(Motion.still(now, at.at(at.x(), n.rails.floor(p.cell()), at.z())), List.of());
            }
        });
        n.rails.cells().stream().filter(c -> n.rails.shape(c).door()).forEach(c -> d.doors.put(WarehouseNet.pos(c), n));
        n.stores.keySet().forEach(id -> d.netOf.put(id, n));
        n.rails.cells().forEach(c -> d.columns.add(BlockPos.asLong(c.x(), 0, c.z())));
    }

    private void step(Porter p, long now) {
        if (!(stores.get(p.id) instanceof GarageBlockEntity garage)) {
            return; // Garage non chargé : le robot attend avec lui
        }
        WarehouseNet net = net(garage);
        if (net == null) {
            return;
        }
        garage.carried().forEach((k, n) -> {
            garage.apply(data.ledger.begin(garage.storeId(), k, -n));
            p.addCargo(k, n);
            data.setDirty();
        });
        leaveBehind(p, net, now);
        if (now < p.motion.end()) {
            if (p.netVersion != net.version) {
                p.netVersion = net.version;
                checkRails(p, net, garage, now);
            }
            return;
        }
        if (p.target != null) {
            Stop s = p.target;
            p.target = null;
            arrive(p, s, now);
        }
        if (now >= p.retryAt) {
            if (p.ridden()) {
                stroll(p, net, garage, now);
            } else {
                decide(p, net, garage, now);
                tellProblem(p, garage);
            }
        }
    }

    /** Ouvre les portes devant les robots, les referme derrière eux. */
    private void doors(@Nullable ServerLevel level, Dim d, long now) {
        if (level == null || d.doors.isEmpty() && d.heldOpen.isEmpty()) {
            return;
        }
        d.doors.forEach((pos, net) -> {
            Cell c = WarehouseNet.cell(pos);
            boolean open = net.garages.stream().map(g -> data.porters.get(g.storeId())).anyMatch(p -> {
                int at = p == null ? -1 : p.path.indexOf(c);
                return at >= 0 && at <= p.path.indexOf(p.here(now)) + DOOR_AHEAD;
            });
            if (!d.heldOpen.containsKey(pos) && level.isLoaded(pos)) {
                PorterDoorBlock.slide(level, pos, open);
            } else if (open) {
                d.heldOpen.merge(pos, now + 2, Math::max);
            }
        });
        d.heldOpen.entrySet().removeIf(e -> !level.isLoaded(e.getKey()) || !PorterDoorBlock.slide(level, e.getKey(), now <= e.getValue()) && now > e.getValue());
    }

    /** Un joueur ouvre une porte à la main, pour quelques secondes. */
    public void openDoor(ServerPlayer player, BlockPos pos) {
        Dim d = dim(player.level());
        WarehouseNet net = d.doors.get(pos);
        if (net != null && net.garages.stream().noneMatch(g -> WarehouseAccess.may(player, g, WarehouseRight.SEE))) {
            WarehouseAccess.refuse(player, WarehouseRight.SEE);
            return;
        }
        d.heldOpen.put(pos.immutable(), now() + DOOR_HELD);
    }

    /** Rend les cases quittées : le robot suivant peut s'y engager. */
    private static void leaveBehind(Porter p, WarehouseNet net, long now) {
        if (p.path.size() < 2) {
            return;
        }
        Pose at = p.motion.at(now);
        Cell c = p.here(now);
        // tant qu'il n'est pas au centre d'une case, il dépasse encore sur la précédente
        boolean inside = Math.abs(at.x() - c.x() - 0.5) + Math.abs(at.z() - c.z() - 0.5) + Math.abs(at.y() - net.rails.floor(c)) < 0.05;
        int from = p.path.indexOf(c) - (inside ? 0 : 1);
        if (from > 0) {
            p.path = List.copyOf(p.path.subList(from, p.path.size()));
            net.traffic.hold(p.id, p.path);
        }
    }

    /** Écarte ceux qui bloquent le robot qui attend depuis le plus longtemps. */
    private void untangle(WarehouseNet net, long now) {
        List<Porter> free = net.garages.stream().map(g -> data.porters.get(g.storeId()))
                .filter(p -> p != null && now >= p.motion.end() && p.target == null)
                .sorted(Comparator.comparing((Porter p) -> p.trip != null).thenComparing(p -> !p.cargo.isEmpty())).toList();
        net.traffic.untangle(net.rails, free.stream().map(p -> p.id).toList(), now).forEach((id, path) -> {
            Porter p = data.porters.get(id);
            ride(p, net, path, planner(p).retract().roll(path, net.rails), 0, now);
        });
    }

    /** La voie a changé pendant qu'il roulait : si une case devant lui a disparu ou qu'un feu est au rouge, il s'arrête où il est. */
    private void checkRails(Porter p, WarehouseNet net, GarageBlockEntity garage, long now) {
        Cell here = p.here(now);
        List<Cell> ahead = p.path.subList(p.path.indexOf(here), p.path.size());
        // la case suivante est déjà entamée : un feu qui passe au rouge sous ses roues ne l'arrête plus
        if (net.rails.whole(ahead) && ahead.stream().skip(2).noneMatch(net.rails::red)) {
            return;
        }
        Pose pose = p.motion.at(now);
        p.target = null;
        p.start(new MotionPlanner(pose, 1).settle(here, net.rails.floor(here)).build(now), List.of(here));
        net.traffic.put(p.id, WarehouseNet.cell(garage.getBlockPos()), here);
        data.setDirty();
    }

    /** Le bras est collé au bloc : l'objet change de main, d'un seul coup et avec un numéro. */
    private void arrive(Porter p, Stop s, long now) {
        Trip t = p.trip;
        WarehouseBlockEntity be = stores.get(s.store());
        if (t == null || !t.stops.remove(s)) {
            return;
        }
        p.serial++;
        data.setDirty();
        if (be == null) {
            t.stops.add(s); // déchargé entre-temps
            return;
        }
        if (be instanceof RegistrarBlockEntity r) {
            r.deliverTo(s.take() ? null : t.remote);
        }
        if (s.take()) {
            long n = Math.min(s.count(), be.takeable(s.key()));
            p.held = n > 0 ? s.key() : null;
            if (n > 0) {
                if (be instanceof WorkBlockEntity w) {
                    orders.taking(t, w, s.key(), n);
                }
                be.apply(data.ledger.begin(be.storeId(), s.key(), -n));
                p.addCargo(s.key(), n);
                moved(t, be, s.key(), -n);
            }
            if (n < s.count()) {
                t.reducePuts(s.key(), s.count() - n);
            }
            return;
        }
        if (be instanceof HubBlockEntity hub) {
            hub.deliverTo(t.player, now + WarehouseConfig.pickupTicks());
        } else if (be instanceof OutputBlockEntity o) {
            o.bin().deliverTo(orders.recipient(t), now + WarehouseConfig.pickupTicks());
        }
        long want = Math.min(s.count(), p.cargo.getOrDefault(s.key(), 0L)), n = Math.min(want, be.owed(s.key()) + be.room(s.key(), want)); // ce qui est dû ne prend pas de place
        if (n > 0) {
            be.apply(data.ledger.begin(be.storeId(), s.key(), n));
            p.addCargo(s.key(), -n);
            moved(t, be, s.key(), n);
            if (be instanceof OutputBlockEntity) {
                contracts.landed(t, be.storeId(), s.key(), n);
            }
            if (t.kind == Trip.Kind.SORT && be instanceof ShelfBlockEntity r && net(be) != null && net(be).home(r, Families.of(s.key()))) {
                r.tidied(s.key(), now);
            }
        }
        p.held = null;
        if (n < s.count() && be instanceof HubBlockEntity && p.cargo.getOrDefault(s.key(), 0L) > 0) {
            t.stops.add(s.withCount(Math.min(s.count() - n, p.cargo.get(s.key()))));
            p.problem = Porter.Problem.HUB_FULL;
            p.retryAt = now + RETRY;
        }
    }

    /** Ce qui entre dans les racks ou en sort, pour les statistiques ; un tri ne change rien au stock. */
    private void moved(Trip t, WarehouseBlockEntity be, ItemKey key, long delta) {
        WarehouseNet net = t.kind != Trip.Kind.SORT && be instanceof ShelfBlockEntity ? net(be) : null;
        if (net != null) {
            net.panels.forEach(x -> x.moved(key, delta));
        }
    }

    /** Une ligne au journal de chaque Panneau de cet Entrepôt. */
    void note(@Nullable WarehouseNet net, String who, History.Act act, ItemKey key, long n) {
        if (net != null && n > 0) {
            net.panels.forEach(x -> x.note(who, act, key, n));
        }
    }

    /** Un joueur s'est servi, ou a posé, à la main. */
    public void byHand(ShelfBlockEntity r, String who, ItemKey key, long delta) {
        WarehouseNet net = net(r);
        note(net, who, delta < 0 ? History.Act.TAKE : History.Act.PUT, key, Math.abs(delta));
        if (net != null && delta != 0) {
            net.panels.forEach(x -> x.moved(key, delta));
        }
    }

    private void decide(Porter p, WarehouseNet net, GarageBlockEntity garage, long now) {
        if (p.trip != null && p.trip.stops.isEmpty()) {
            if (p.trip.kind == Trip.Kind.FETCH && p.trip.wanted != null) {
                p.trip.asked().forEach((k, n) -> note(net, p.trip.playerName, History.Act.TAKE, k, n));
            }
            finished(p.trip);
            p.trip = null;
            data.setDirty();
        }
        Cell at = p.cell();
        p.netVersion = net.version;
        if (p.trip == null) {
            p.trip = nextTrip(p, net, at);
            if (p.trip == null && p.cargo.isEmpty()) {
                p.trip = sortTrip(p, net, at);
            }
            if (p.trip != null) {
                data.setDirty();
            }
        }
        if (p.trip == null) {
            p.problem = p.cargo.isEmpty() ? Porter.Problem.NONE : net.racks.stream().anyMatch(r -> net.best(at, r.storeId()) != null) ? Porter.Problem.FULL : Porter.Problem.NO_PATH;
            p.retryAt = now + (p.cargo.isEmpty() ? 5 : RETRY);
            goHome(p, net, garage, now);
            return;
        }
        Stop next = nearest(net, at, p.trip.stops);
        if (next == null) {
            boolean unloaded = p.trip.stops.stream().anyMatch(s -> !stores.containsKey(s.store()));
            p.problem = unloaded ? Porter.Problem.UNLOADED : Porter.Problem.NO_PATH;
            p.retryAt = now + RETRY;
            net.traffic.content(p.id);
            if (givesUp(p, now)) {
                return;
            }
            if (p.trip.kind != Trip.Kind.FETCH) {
                p.trip = null; // personne ne l'attend : il cherchera autre chose, et rangera ce qu'il porte ailleurs
                data.setDirty();
            }
            return;
        }
        boolean hubFull = !next.take() && stores.get(next.store()) instanceof HubBlockEntity h && h.room(next.key(), 1) == 0;
        p.problem = hubFull ? Porter.Problem.HUB_FULL : Porter.Problem.NONE;
        if (hubFull && p.motion.last().arm() == 1) {
            p.retryAt = now + RETRY; // il est devant : il attend que quelqu'un vide le retrait
            net.traffic.content(p.id);
            givesUp(p, now);
            return;
        }
        if (!hubFull) {
            p.blockedSince = 0;
        }
        go(p, net, net.best(at, next.store()), next, now);
    }

    private void go(Porter p, WarehouseNet net, WarehouseNet.Access a, Stop stop, long now) {
        List<Cell> path = path(p, net, a.cell(), now);
        if (path.isEmpty()) {
            fold(p, now);
            return;
        }
        long lift = (long) Math.abs(a.level() - p.motion.last().mast()) * WarehouseConfig.energyPerLevel() + WarehouseConfig.energyPerGesture();
        p.target = stop;
        ride(p, net, path, planner(p).retract().roll(path, net.rails).mast(a.level(), MotionPlanner.yaw(a.dir())).extend(), lift, now);
    }

    /** Demande la voie. Vide : un autre robot passe d'abord, on redemande bientôt. */
    private static List<Cell> path(Porter p, WarehouseNet net, Cell to, long now) {
        if (p.cell().equals(to)) {
            net.traffic.content(p.id);
            return List.of(to);
        }
        List<Cell> path = net.traffic.ask(net.rails, p.id, to, now);
        p.waiting = path.isEmpty();
        p.retryAt = p.waiting ? now + 5 : p.retryAt;
        return path;
    }

    private MotionPlanner planner(Porter p) {
        double slow = p.slow ? WarehouseConfig.slowFactor() : 1;
        return new MotionPlanner(p.motion.last(), slow / boost(p, GarageUpgradeItem.Kind.SPEED), slow / boost(p, GarageUpgradeItem.Kind.ARM));
    }

    private double boost(Porter p, GarageUpgradeItem.Kind kind) {
        return stores.get(p.id) instanceof GarageBlockEntity g ? GarageUpgradeItem.factor(g.level(kind)) : 1;
    }

    /**
     * À qui revient ce travail : les Garages qui l'acceptent, ou tous si aucun ne l'accepte. Un réglage ne laisse jamais une
     * demande sans personne.
     */
    private static List<GarageBlockEntity> crew(List<GarageBlockEntity> all, Predicate<Duty> suits) {
        List<GarageBlockEntity> out = all.stream().filter(g -> suits.test(g.duty())).toList();
        return out.isEmpty() ? all : out;
    }

    private static List<Cell> cells(WarehouseNet net, UUID store) {
        return net.access(store).stream().map(WarehouseNet.Access::cell).toList();
    }

    /** Garages qui peuvent faire cette tournée : le bon travail, et tous ses racks dans leur zone. */
    private static List<GarageBlockEntity> crew(WarehouseNet net, Trip t) {
        List<GarageBlockEntity> does = crew(net.garages, d -> d.does(t.kind));
        return crew(does, d -> t.stops.stream().filter(s -> net.stores.get(s.store()) instanceof ShelfBlockEntity).allMatch(s -> d.covers(cells(net, s.store()))));
    }

    private void fold(Porter p, long now) {
        if (p.motion.last().arm() > 0) {
            boolean waiting = p.waiting;
            p.start(planner(p).retract().build(now), List.of());
            p.waiting = waiting;
        } else {
            p.held = null;
        }
    }

    private void ride(Porter p, WarehouseNet net, List<Cell> path, MotionPlanner plan, long lift, long now) {
        // aller plus vite coûte plus cher
        pay(p, net, (long) ((path.size() - 1) * WarehouseConfig.energyPerBlock() * boost(p, GarageUpgradeItem.Kind.SPEED)) + lift);
        p.start(plan.build(now), path);
    }

    private void goHome(Porter p, WarehouseNet net, GarageBlockEntity garage, long now) {
        Cell home = WarehouseNet.cell(garage.getBlockPos());
        p.waiting = false;
        if (Double.isInfinite(net.seconds(p.cell(), home))) {
            net.traffic.content(p.id); // le rail du Garage est coupé : il attend sur place
            fold(p, now);
            return;
        }
        List<Cell> path = path(p, net, home, now);
        if (path.size() < 2) {
            fold(p, now);
            return;
        }
        ride(p, net, path, planner(p).retract().roll(path, net.rails), 0, now);
    }

    // --- promenade ---

    private static final double MOUNT_REACH = 6;
    private static final int STROLL_MEMORY = 3;

    /** Posture d'un robot de cette dimension en ce moment ; {@code null} s'il n'existe plus. */
    @Nullable
    public Pose pose(UUID porter, ResourceKey<Level> dim) {
        Porter p = data.porters.get(porter);
        return p == null || !p.dim.equals(dim) || !stores.containsKey(porter) ? null : p.motion.at(now());
    }

    // --- ce que l'Entrepôt raconte ---

    /** Objets différents gardés pour le résumé d'un absent. */
    private static final int MAX_AWAY = 64;
    /** Attente avant le résumé : le temps d'arriver et de s'identifier. */
    private static final int HELLO = 100;
    /** Racks presque pleins : prévenu à partir de là, et de nouveau seulement s'ils se sont vidés entre-temps. */
    private static final int CROWDED = 90, EASED = 85;
    private static final int GLOW_RANGE = 64;
    private final Map<UUID, Long> arriving = new HashMap<>();
    /** Garages des Entrepôts dont le propriétaire est déjà prévenu. */
    private final Set<UUID> crowded = new java.util.HashSet<>();

    @Nullable
    ServerPlayer online(UUID player) {
        return server.getPlayerList().getPlayer(player);
    }

    @Nullable
    WarehouseNet netOf(UUID store) {
        WarehouseBlockEntity be = stores.get(store);
        return be == null ? null : net(be);
    }

    /** Une commande vient d'arriver : le Terminal brille pour celui qui l'attend, ou elle est gardée pour son retour. */
    void made(Order o, Trip t) {
        ServerPlayer p = online(o.player);
        if (p == null) {
            Map<ItemKey, Long> m = data.away.computeIfAbsent(o.player, k -> new java.util.LinkedHashMap<>());
            if (m.size() < MAX_AWAY || m.containsKey(o.card.result().key())) {
                m.merge(o.card.result().key(), o.wanted(), Long::sum);
                data.setDirty();
            }
            return;
        }
        List<BlockPos> at = t.stops.stream().filter(s -> !s.take()).map(s -> stores.get(s.store()))
                .filter(b -> b instanceof fr.eriniumgroup.skyzer.warehouse.craft.OutputBlockEntity && b.getLevel() == p.level() && b.getBlockPos().closerThan(p.blockPosition(), GLOW_RANGE))
                .map(WarehouseBlockEntity::getBlockPos).distinct().toList();
        if (!at.isEmpty()) {
            PorterPackets.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new fr.eriniumgroup.skyzer.warehouse.net.S2CGlow(at));
        }
    }

    /** Ce qui est arrivé en son absence, pas encore annoncé. */
    public Map<ItemKey, Long> away(UUID player) {
        return Map.copyOf(data.away.getOrDefault(player, Map.of()));
    }

    public void arrived(ServerPlayer p) {
        arriving.put(p.getUUID(), now() + HELLO);
    }

    /** Le résumé de ce qui s'est passé sans lui : trois alertes au plus. */
    private void hello(ServerPlayer p, long real) {
        Map<ItemKey, Long> m = data.away.remove(p.getUUID());
        if (m != null && !m.isEmpty()) {
            data.setDirty();
            Map.Entry<ItemKey, Long> most = java.util.Collections.max(m.entrySet(), Map.Entry.comparingByValue());
            alert(p, true, Texts.tr("warehouse.alert.away"), m.size() == 1 ? Texts.tr("warehouse.alert.items", most.getValue(), most.getKey().stack(1).getHoverName())
                    : Texts.tr("warehouse.alert.away.more", most.getValue(), most.getKey().stack(1).getHoverName(), m.size() - 1), most.getKey().stack(1));
        }
        data.orders.stream().filter(o -> o.player.equals(p.getUUID()) && o.group == null && !o.cancelled && o.cause.alarming()).findFirst()
                .ifPresent(o -> alert(p, false, Texts.tr("warehouse.alert.blocked"), Texts.tr("warehouse.cause." + o.cause.id()), o.card.result().key().stack(1)));
        dims.values().stream().flatMap(d -> d.nets.stream()).flatMap(n -> n.panels.stream()
                        .filter(b -> p.getUUID().equals(b.owner())).limit(1)
                        .flatMap(b -> b.flow().keys().stream().filter(k -> !DropItem.is(k)).toList().stream()
                                .map(k -> Map.entry(k, b.flow().left(k, n.stock().getOrDefault(k, 0L), real).orElse(Long.MAX_VALUE)))))
                .filter(e -> e.getValue() < fr.eriniumgroup.skyzer.warehouse.panel.Flow.DAY).min(Map.Entry.comparingByValue())
                .ifPresent(e -> alert(p, false, Texts.tr("warehouse.alert.soon"), Texts.tr("warehouse.alert.soon.item", e.getKey().stack(1).getHoverName()), e.getKey().stack(1)));
    }

    /** Part des cases de racks déjà prises, en pour cent. */
    public static int fill(WarehouseNet net) {
        long used = 0, all = 0;
        for (ShelfBlockEntity r : net.racks) {
            used += r.usedCases();
            all += r.cases();
        }
        return all == 0 ? 0 : (int) (100 * used / all);
    }

    private void crowding(WarehouseNet net) {
        int fill = fill(net);
        List<UUID> ids = net.garages.stream().map(GarageBlockEntity::storeId).toList();
        if (fill < EASED) {
            ids.forEach(crowded::remove);
        } else if (fill >= CROWDED && !ids.isEmpty() && ids.stream().noneMatch(crowded::contains)) {
            crowded.addAll(ids);
            WarehouseAccess.keepers(server, net.garages.get(0)).forEach(p -> alert(p, false, Texts.tr("warehouse.alert.crowded"), Texts.tr("warehouse.alert.crowded.now", fill),
                    new net.minecraft.world.item.ItemStack(WarehouseContent.rack(fr.eriniumgroup.skyzer.warehouse.rack.RackTier.BASE))));
        }
    }

    private void beacons(WarehouseNet net) {
        boolean late = data.queue.stream().anyMatch(t -> t.stops.stream().anyMatch(s -> net.stores.containsKey(s.store())));
        for (GarageBlockEntity g : net.garages) {
            Porter p = data.porters.get(g.storeId());
            Beacon b = p == null || p.problem == Porter.Problem.UNLOADED ? Beacon.OFF : p.problem != Porter.Problem.NONE ? Beacon.STUCK : late && p.trip != null ? Beacon.WAITING : Beacon.OFF;
            if (g.getBlockState().getValue(GarageBlock.BEACON) != b) {
                g.getLevel().setBlock(g.getBlockPos(), g.getBlockState().setValue(GarageBlock.BEACON, b), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    // --- liste blanche ---

    /** Joueurs qu'un propriétaire laisse entrer dans ses Entrepôts. */
    private static final int MAX_GUESTS = 64;

    @Nullable
    public Guest guest(UUID owner, UUID player) {
        return data.guests.getOrDefault(owner, Map.of()).get(player);
    }

    public List<Guest> guests(UUID owner) {
        return List.copyOf(data.guests.getOrDefault(owner, Map.of()).values());
    }

    /** Ajoute ce joueur, ou change ses droits ; faux si la liste est pleine. */
    public boolean welcome(UUID owner, Guest g) {
        Map<UUID, Guest> list = data.guests.computeIfAbsent(owner, k -> new java.util.LinkedHashMap<>());
        if (!list.containsKey(g.id()) && list.size() >= MAX_GUESTS) {
            return false;
        }
        list.put(g.id(), g);
        data.setDirty();
        return true;
    }

    public void expel(UUID owner, UUID player) {
        if (data.guests.getOrDefault(owner, Map.of()).remove(player) != null) {
            data.setDirty();
        }
    }

    /** Un joueur monte sur un robot. */
    public void ride(ServerPlayer player, UUID porter) {
        Porter p = data.porters.get(porter);
        if (p == null || !WarehouseConfig.enabled() || player.isPassenger() || player.isSpectator() || !p.dim.equals(player.level().dimension())
                || !(stores.get(porter) instanceof GarageBlockEntity garage)) {
            return;
        }
        Pose at = p.motion.at(now());
        if (player.distanceToSqr(at.x(), at.y() + 0.5, at.z()) > MOUNT_REACH * MOUNT_REACH) {
            return;
        }
        if (!WarehouseAccess.check(player, garage, WarehouseRight.SEE)) {
            return;
        }
        if (p.ridden()) {
            WarehouseAccess.refuse(player, "warehouse.seat.taken");
            return;
        }
        SeatEntity seat = SeatEntity.on(player.serverLevel(), porter, at);
        if (player.serverLevel().addFreshEntity(seat)) {
            if (player.startRiding(seat)) {
                p.seat = seat;
                p.retryAt = 0;
            } else {
                seat.discard();
            }
        }
    }

    /**
     * Il porte quelqu'un : il va d'un bout à l'autre des rails, mât baissé. Son travail passe aux autres ; s'il a déjà des
     * objets dans la soute, il finira sa tournée quand le joueur sera descendu.
     */
    private void stroll(Porter p, WarehouseNet net, GarageBlockEntity garage, long now) {
        if (p.trip != null && p.cargo.isEmpty()) {
            if (p.trip.kind == Trip.Kind.FETCH && !p.trip.stops.isEmpty()) {
                data.queue.add(0, p.trip);
            }
            p.trip = null;
            data.setDirty();
        }
        p.problem = Porter.Problem.NONE;
        p.netVersion = net.version;
        p.retryAt = now + 5;
        Set<Cell> back = net.rails.roundTrip(WarehouseNet.cell(garage.getBlockPos()));
        Cell to = net.rails.secondsFrom(p.cell()).entrySet().stream()
                .filter(e -> back.contains(e.getKey()) && !net.rails.isDock(e.getKey()) && !e.getKey().equals(p.cell()) && !p.strolled.contains(e.getKey()))
                .max(Map.Entry.<Cell, Double>comparingByValue().thenComparing(e -> e.getKey().hashCode())).map(Map.Entry::getKey).orElse(null);
        if (to == null) {
            p.strolled.clear();
            net.traffic.content(p.id);
            fold(p, now);
            return;
        }
        List<Cell> path = path(p, net, to, now);
        if (path.size() < 2) {
            fold(p, now);
            return;
        }
        p.strolled.add(to);
        if (p.strolled.size() > STROLL_MEMORY) {
            p.strolled.remove(0);
        }
        ride(p, net, path, planner(p).retract().roll(path, net.rails), 0, now);
    }

    /** Un autre robot est mieux placé pour ce travail : on le lui laisse. */
    boolean othersCloser(Porter p, WarehouseNet net, List<GarageBlockEntity> crew, UUID store, long now) {
        if (net.access(store).isEmpty()) {
            return false;
        }
        Cell to = net.access(store).get(0).cell();
        double mine = net.seconds(p.cell(), to);
        for (GarageBlockEntity g : crew) {
            Porter q = data.porters.get(g.storeId());
            if (q == null || q == p || q.ridden()) {
                continue;
            }
            double his = net.seconds(q.cell(), to);
            boolean idle = q.trip == null && q.cargo.isEmpty() && now >= q.motion.end() && q.retryAt <= now + 5;
            if (Double.isInfinite(mine) ? !Double.isInfinite(his) : idle && (his < mine || his == mine && q.id.compareTo(p.id) < 0)) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private Trip nextTrip(Porter p, WarehouseNet net, Cell at) {
        if (!p.cargo.isEmpty()) {
            List<Stop> stops = new ArrayList<>();
            for (Room room : List.of(new Room(net, at, p), new Room(net, at, null))) {
                if (stops.isEmpty()) {
                    p.cargo.forEach((k, n) -> stops.addAll(room.place(k, n)));
                }
            }
            return stops.isEmpty() ? null : Trip.own(Trip.Kind.STORE, stops);
        }
        Trip debt = debtTrip(p, net);
        if (debt != null) {
            return debt;
        }
        // S6.3 : les joueurs, puis les fabrications, puis le rangement
        Trip asked = queued(p, net, true);
        if (asked != null) {
            return asked;
        }
        List<GarageBlockEntity> pickers = crew(net.garages, d -> d.does(Trip.Kind.HARVEST));
        Trip made = net.works.isEmpty() || !has(pickers, p) ? null : orders.harvest(p, net, pickers);
        if (made != null) {
            return made;
        }
        Trip next = queued(p, net, false);
        if (next == null) {
            next = storeTrip(p, net);
        }
        return next != null ? next : exportTrip(p, net);
    }

    /** Première tournée en attente que ce Porteur peut prendre : demandes de joueurs, ou toutes les autres. */
    @Nullable
    private Trip queued(Porter p, WarehouseNet net, boolean players) {
        for (Trip t : data.queue) {
            if (players != (t.kind == Trip.Kind.FETCH) || t.stops.isEmpty() || !net.stores.containsKey(t.stops.get(0).store())) {
                continue;
            }
            List<GarageBlockEntity> crew = crew(net, t);
            if (has(crew, p) && !othersCloser(p, net, crew, t.stops.get(0).store(), now())) {
                data.queue.remove(t);
                return t;
            }
        }
        return null;
    }

    /** Après une coupure : rapporter des racks ce qu'un bloc a laissé partir en double, voir {@link WarehouseBlockEntity#owe}. */
    @Nullable
    private Trip debtTrip(Porter p, WarehouseNet net) {
        for (UUID id : List.copyOf(debtors)) {
            WarehouseBlockEntity be = stores.get(id);
            if (be == null || be.debts().isEmpty()) {
                debtors.remove(id);
                continue;
            }
            if (!net.stores.containsKey(id) || net.access(id).isEmpty() || net.later(List.of("debt", id), now())) {
                continue;
            }
            Map<ItemKey, Long> coming = coming(id);
            List<Stop> stops = new ArrayList<>(), puts = new ArrayList<>();
            be.debts().forEach((k, n) -> {
                List<Stop> takes = gather(net, net.access(id).get(0).cell(), k, n - coming.getOrDefault(k, 0L), stops);
                long got = takes.stream().mapToLong(Stop::count).sum();
                if (got > 0) {
                    stops.addAll(takes);
                    puts.add(new Stop(id, k, got, false));
                }
            });
            if (!stops.isEmpty()) {
                stops.addAll(puts);
                return Trip.own(Trip.Kind.STORE, stops);
            }
            net.postpone(List.of("debt", id), now() + SEARCH_AGAIN);
        }
        return null;
    }

    /** Vider un dépôt de Hub, un Importeur, ou un Exporteur dont le choix a changé. */
    @Nullable
    private Trip storeTrip(Porter p, WarehouseNet net) {
        List<GarageBlockEntity> crew = crew(net.garages, d -> d.does(Trip.Kind.STORE));
        if (!has(crew, p)) {
            return null;
        }
        for (WarehouseBlockEntity hub : Stream.of(net.hubs, net.ports, net.registrars).<WarehouseBlockEntity>flatMap(List::stream).toList()) {
            Map<ItemKey, Long> in = net.access(hub.storeId()).isEmpty() || net.later(List.of(hub.storeId(), p.id), now()) ? Map.of() : unclaimed(hub);
            if (in.isEmpty() || !hub.settled(now()) || othersCloser(p, net, crew, hub.storeId(), now())) {
                continue;
            }
            // plusieurs robots se partagent un gros dépôt, type par type
            int share = (in.size() + crew.size() - 1) / crew.size();
            Room room = new Room(net, net.access(hub.storeId()).get(0).cell(), p);
            List<Stop> stops = new ArrayList<>();
            for (Map.Entry<ItemKey, Long> e : in.entrySet()) {
                List<Stop> puts = share == 0 ? List.of() : room.place(e.getKey(), e.getValue());
                long placed = puts.stream().mapToLong(Stop::count).sum();
                if (placed > 0) {
                    stops.add(new Stop(hub.storeId(), e.getKey(), placed, true));
                    stops.addAll(puts);
                    share--;
                }
            }
            if (!stops.isEmpty()) {
                if (hub instanceof PortBlockEntity port) {
                    port.collected();
                }
                return Trip.own(Trip.Kind.STORE, stops);
            }
            net.postpone(List.of(hub.storeId(), p.id), now() + SEARCH_AGAIN); // aucun rack de sa zone n'a de place
        }
        return null;
    }

    /** Garnir un Exporteur. */
    @Nullable
    private Trip exportTrip(Porter p, WarehouseNet net) {
        List<GarageBlockEntity> crew = crew(net.garages, d -> d.does(Trip.Kind.EXPORT));
        if (!has(crew, p) || net.ports.stream().noneMatch(PortBlockEntity::exporter)) {
            return null;
        }
        long now = now();
        Map<ItemKey, Long> promised = promised(net);
        for (PortBlockEntity port : net.ports) {
            if (!port.exporter() || net.access(port.storeId()).isEmpty() || net.later(port.storeId(), now)) {
                continue;
            }
            Map<ItemKey, Long> want = port.wanted(net, coming(port.storeId()), k -> net.stock().getOrDefault(k, 0L) - promised.getOrDefault(k, 0L), now);
            if (want.isEmpty()) {
                net.postpone(port.storeId(), now + SEARCH_AGAIN);
            }
            if (want.isEmpty() || othersCloser(p, net, crew, port.storeId(), now)) {
                continue;
            }
            Cell from = net.access(port.storeId()).get(0).cell();
            List<Stop> stops = new ArrayList<>(), puts = new ArrayList<>();
            want.forEach((k, n) -> {
                List<Stop> takes = gather(net, from, k, Math.min(n, spare(net, k, stops) - port.keep(k)), stops);
                long got = takes.stream().mapToLong(Stop::count).sum();
                if (got > 0) {
                    stops.addAll(takes);
                    puts.add(new Stop(port.storeId(), k, got, false));
                }
            });
            if (!stops.isEmpty()) {
                port.served(now);
                stops.addAll(puts);
                return Trip.own(Trip.Kind.EXPORT, stops);
            }
            net.postpone(port.storeId(), now + SEARCH_AGAIN);
        }
        return null;
    }

    /** Rien d'autre à faire : remettre une case à sa place. */
    @Nullable
    private Trip sortTrip(Porter p, WarehouseNet net, Cell at) {
        Duty duty = net.stores.get(p.id) instanceof GarageBlockEntity g ? g.duty() : Duty.ANY;
        if (!duty.sort() || net.rested.getOrDefault(p.id, -1L) == net.revision || net.later(p.id, now()) || p.slow || server.getAverageTickTime() > SORT_TICK) {
            return null;
        }
        long now = now();
        Room room = new Room(net, at, null);
        List<Stop> stops = Tidy.next(net, room::of, (r, k) -> room.busy(r, k) || r.justTidied(k, now),
                r -> net.best(at, r.storeId()) != null && duty.covers(cells(net, r.storeId())), f -> net.hubs.stream().mapToLong(h -> h.asks(f)).sum());
        if (stops.isEmpty()) {
            net.rested.put(p.id, net.revision);
            net.postpone(p.id, now + SEARCH_AGAIN);
        }
        return stops.isEmpty() ? null : Trip.own(Trip.Kind.SORT, stops);
    }

    private static boolean has(List<GarageBlockEntity> crew, Porter p) {
        return crew.stream().anyMatch(g -> g.storeId().equals(p.id));
    }

    /** Ce qui est posé dans le dépôt et qu'aucun robot ne vient déjà chercher. */
    Map<ItemKey, Long> unclaimed(WarehouseBlockEntity hub) {
        Map<ItemKey, Long> m = hub.deposited();
        Map<ItemKey, Long> taken = leaving(hub.storeId());
        m.replaceAll((k, n) -> n - taken.getOrDefault(k, 0L));
        m.values().removeIf(n -> n <= 0);
        return m;
    }

    private void work(WarehouseNet net, PortBlockEntity port) {
        port.work(net, k -> trips().stream().filter(t -> t.kind == Trip.Kind.STORE).flatMap(t -> t.stops.stream())
                .filter(x -> !x.take() && x.key().equals(k) && net.stores.containsKey(x.store())).mapToLong(Stop::count).sum());
        if (!port.exporter() && port.state() == fr.eriniumgroup.skyzer.warehouse.port.PortState.OK && full(net, port)) {
            port.full();
        }
    }

    /** Ce qui traîne au retrait d'un Hub repart vers les racks, s'ils ont de la place : sinon il boucherait aussi le dépôt. */
    private void forgotten(WarehouseNet net, HubBlockEntity hub, long now) {
        long delay = WarehouseConfig.hubTidyTicks();
        if (delay > 0 && !net.access(hub.storeId()).isEmpty() && !full(net, hub)) {
            Room room = new Room(net, net.access(hub.storeId()).get(0).cell(), null);
            hub.tidy(i -> hub.output().stale(i, now, delay)
                    && !room.place(ItemKey.of(hub.output().getStackInSlot(i)), hub.output().getStackInSlot(i).getCount()).isEmpty());
        }
    }

    /** Un dépôt attend mais aucun rack n'a de place. */
    public boolean full(WarehouseNet net, WarehouseBlockEntity hub) {
        if (net.access(hub.storeId()).isEmpty()) {
            return false;
        }
        Map<ItemKey, Long> in = unclaimed(hub);
        if (in.isEmpty()) {
            return false; // rien à ranger : inutile de compter toutes les places
        }
        Room room = new Room(net, net.access(hub.storeId()).get(0).cell(), null);
        return in.keySet().stream().anyMatch(k -> room.place(k, 1).isEmpty());
    }

    private void finished(Trip t) {
        orders.finished(t);
        ServerPlayer player = t.player == null ? null : server.getPlayerList().getPlayer(t.player);
        if (player != null && t.wanted != null && t.remote == null && t.contract == null) {
            alert(player, true, Texts.tr("warehouse.alert.ready"), t.basket.isEmpty() ? Texts.tr("warehouse.alert.items", t.wantedCount, t.wanted.stack(1).getHoverName())
                    : Texts.tr("warehouse.alert.basket", t.basket.size()), t.wanted.stack(1));
        }
    }

    /** Prévient ce joueur s'il est connecté. */
    void alert(UUID to, boolean ready, Component title, Component text, ItemStack icon) {
        ServerPlayer p = server.getPlayerList().getPlayer(to);
        if (p != null) {
            alert(p, ready, title, text, icon);
        }
    }

    private static void alert(ServerPlayer to, boolean ready, Component title, Component text, ItemStack icon) {
        PorterPackets.CHANNEL.send(PacketDistributor.PLAYER.with(() -> to), new S2CAlert(ready, title, text, icon));
    }

    /** Un nouveau blocage s'entend une fois sur place, et prévient celui dont la demande attend. */
    private void tellProblem(Porter p, GarageBlockEntity garage) {
        if (p.problem == p.told) {
            return;
        }
        p.told = p.problem;
        if (p.problem == Porter.Problem.NONE || p.problem == Porter.Problem.UNLOADED || garage.getLevel() == null) {
            return;
        }
        Pose at = p.motion.last();
        garage.getLevel().playSound(null, at.x(), at.y() + at.mast() + 0.5, at.z(), WarehouseSounds.WAIT.get(), SoundSource.BLOCKS, 1F, 1F);
        ServerPlayer player = p.trip == null || p.trip.player == null ? null : server.getPlayerList().getPlayer(p.trip.player);
        if (player != null && p.trip.wanted != null) {
            alert(player, false, Texts.tr("warehouse.alert.blocked"), Texts.tr("warehouse.problem." + p.problem.name().toLowerCase(java.util.Locale.ROOT)), p.trip.wanted.stack(1));
        }
    }

    /** Débite le trajet ; sans assez de courant, le robot part au ralenti. Le Garage le fait entendre quand cela change. */
    private void pay(Porter p, WarehouseNet net, long cost) {
        boolean slow = !net.spend(cost);
        if (slow != p.slow && net.stores.get(p.id) instanceof GarageBlockEntity garage && garage.getLevel() != null) {
            garage.getLevel().playSound(null, garage.getBlockPos(), (slow ? WarehouseSounds.GARAGE_STOP : WarehouseSounds.GARAGE_START).get(), SoundSource.BLOCKS, 1F, 1F);
        }
        p.slow = slow;
    }

    public Component describe(GarageBlockEntity g) {
        Porter p = data.porters.get(g.storeId());
        Component state = g.status() != fr.eriniumgroup.skyzer.warehouse.net.BlockStatus.OK ? Texts.tr("warehouse.status." + g.status().id())
                : p == null || p.problem == Porter.Problem.NONE ? Texts.tr(p != null && p.waiting ? "warehouse.robot.waiting" : p != null && p.trip != null ? "warehouse.robot.working" : "warehouse.robot.idle")
                : Texts.tr("warehouse.problem." + p.problem.name().toLowerCase(java.util.Locale.ROOT));
        return Texts.tr("warehouse.garage.info", String.format("%,d", g.energy()), String.format("%,d", g.capacity()), state);
    }
}
