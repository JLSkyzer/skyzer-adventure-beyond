package fr.eriniumgroup.skyzer.warehouse;

import fr.eriniumgroup.skyzer.warehouse.garage.Duty;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageUpgradeItem;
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
import fr.eriniumgroup.skyzer.warehouse.porter.Motion;
import fr.eriniumgroup.skyzer.warehouse.porter.MotionPlanner;
import fr.eriniumgroup.skyzer.warehouse.porter.Pose;
import fr.eriniumgroup.skyzer.warehouse.porter.Porter;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackItem;
import fr.eriniumgroup.skyzer.warehouse.rack.RackStorage;
import fr.eriniumgroup.skyzer.warehouse.rail.Cell;
import fr.eriniumgroup.skyzer.warehouse.rail.PorterDoorBlock;
import fr.eriniumgroup.skyzer.warehouse.rail.RailMap;
import fr.eriniumgroup.skyzer.warehouse.trip.Stop;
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
import java.util.stream.Stream;

/**
 * Le cerveau des Entrepôts : quels blocs vont ensemble, quel robot fait quoi, et quand un objet passe d'un bloc à une soute.
 * Tout se décide ici, sur le fil du serveur.
 */
public final class WarehouseService {

    /** Délai entre l'écriture d'un chunk et l'oubli de ses mouvements par le registre : le temps que le disque suive. */
    private static final int PERSIST_DELAY = 1200;
    private static final int RETRY = 60;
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
    private final ArrayDeque<Persisting> persisting = new ArrayDeque<>();
    private long versions;

    private WarehouseService(MinecraftServer server) {
        this.server = server;
        this.data = SkyzerData.get(server, "warehouse", WarehouseData::load, WarehouseData::new);
        this.data.clock = this::now;
    }

    public static WarehouseService get(MinecraftServer server) {
        if (current == null || current.server != server) {
            current = new WarehouseService(server);
        }
        return current;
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
            get(sl.getServer()).dim(sl).dirty = true;
        }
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
        Cell c = WarehouseNet.cell(pos);
        for (WarehouseNet n : d.nets) {
            for (int h = 0; h <= WarehouseNet.MAX_LEVEL; h++) {
                if (n.rails.has(c.up(-h))) {
                    d.dirty = true;
                    return;
                }
            }
        }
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
            spill(be, op.key(), be.revert(op));
        }
        for (Op<ItemKey> op : data.ledger.missing(be.storeId(), be.log())) {
            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] Warehouse: replaying {} x{} at {} (the block was older)", op.key(), op.delta(), be.getBlockPos());
            long left = be.apply(op);
            if (op.delta() > 0) {
                spill(be, op.key(), left);
            } else if (left > 0) {
                SkyzerBeyond.LOGGER.error("[skyzer_beyond] Warehouse: {} x{} missing at {}", op.key(), left, be.getBlockPos());
            }
        }
    }

    /** Ce qui n'a plus aucune place tombe devant le bloc plutôt que de disparaître. */
    private void spill(WarehouseBlockEntity be, ItemKey key, long n) {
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

    private List<Trip> trips() {
        return Stream.concat(data.queue.stream(), data.porters.values().stream().map(p -> p.trip).filter(java.util.Objects::nonNull)).toList();
    }

    private long reservedOut(UUID store, @Nullable ItemKey key) {
        long n = 0;
        for (Trip t : trips()) {
            for (Stop s : t.stops) {
                n += s.take() && s.store().equals(store) && s.key().equals(key) ? s.count() : 0;
            }
        }
        return n;
    }

    private Map<ItemKey, Long> coming(UUID store) {
        Map<ItemKey, Long> m = new LinkedHashMap<>();
        for (Trip t : trips()) {
            for (Stop s : t.stops) {
                if (!s.take() && s.store().equals(store)) {
                    m.merge(s.key(), s.count(), Long::sum);
                }
            }
        }
        return m;
    }

    /** Tout ce qui est promis à une tournée, par type. */
    public Map<ItemKey, Long> promised(WarehouseNet net) {
        Map<ItemKey, Long> m = new HashMap<>();
        for (Trip t : trips()) {
            for (Stop s : t.stops) {
                if (s.take() && net.stores.get(s.store()) instanceof RackBlockEntity) {
                    m.merge(s.key(), s.count(), Long::sum);
                }
            }
        }
        return m;
    }

    /** Racks tels qu'ils seront une fois arrivé ce qui est en route : on n'y promet pas deux fois la même place. */
    private final class Room {
        private final WarehouseNet net;
        private final Map<UUID, RackStorage<ItemKey>> future = new HashMap<>();
        private final Map<UUID, Map<ItemKey, Long>> coming = new HashMap<>();
        private final List<RackBlockEntity> near;

        /** @param by robot qui rangera : il laisse les racks réservés à d'autres ; {@code null} : tous les racks */
        Room(WarehouseNet net, Cell from, @Nullable Porter by) {
            this.net = net;
            for (Trip t : trips()) {
                for (Stop s : t.stops) {
                    if (!s.take()) {
                        coming.computeIfAbsent(s.store(), k -> new LinkedHashMap<>()).merge(s.key(), s.count(), Long::sum);
                    }
                }
            }
            Map<UUID, Double> cost = new HashMap<>();
            for (RackBlockEntity r : net.racks) {
                WarehouseNet.Access a = net.best(from, r.storeId());
                if (a != null && (by == null || has(crew(crew(net.garages, d -> d.does(Trip.Kind.STORE)), d -> d.covers(cells(net, r.storeId()))), by))) {
                    cost.put(r.storeId(), net.cost(from, a));
                }
            }
            this.near = net.racks.stream().filter(r -> cost.containsKey(r.storeId())).sorted(Comparator.comparingDouble(r -> cost.get(r.storeId()))).toList();
        }

        private RackStorage<ItemKey> of(RackBlockEntity r) {
            return future.computeIfAbsent(r.storeId(), k -> {
                RackStorage<ItemKey> s = r.storage().copy();
                coming.getOrDefault(k, Map.of()).forEach(s::insert);
                return s;
            });
        }

        /** Où ranger : d'abord avec le même objet, puis la case vide la plus proche. */
        List<Stop> place(ItemKey key, long n) {
            List<Stop> out = new ArrayList<>();
            if (RackItem.hasContent(key.stack(1))) {
                return out; // pas de rack plein dans un rack
            }
            long left = n;
            for (int pass = 0; pass < 2 && left > 0; pass++) {
                for (RackBlockEntity r : near) {
                    RackStorage<ItemKey> s = of(r);
                    if (pass == 0 && s.count(key) == 0) {
                        continue;
                    }
                    long got = s.insert(key, left);
                    if (got > 0) {
                        out.add(new Stop(r.storeId(), key, got, false));
                        left -= got;
                    }
                    if (left == 0) {
                        break;
                    }
                }
            }
            return out;
        }
    }

    // --- main du joueur sur la façade ---

    public long handInsert(RackBlockEntity r, int slot, ItemKey key, long n) {
        RackStorage<ItemKey> future = r.storage().copy();
        Map<ItemKey, Long> coming = coming(r.storeId());
        // la main ne prend pas la place promise à un robot : le plus grand dépôt après lequel tout ce qui arrive entre encore
        long low = 0, high = future.copy().insert(slot, key, n);
        while (low < high) {
            long mid = (low + high + 1) / 2;
            RackStorage<ItemKey> s = future.copy();
            s.insert(slot, key, mid);
            if (coming.entrySet().stream().allMatch(e -> s.insert(e.getKey(), e.getValue()) == e.getValue())) {
                low = mid;
            } else {
                high = mid - 1;
            }
        }
        return low == 0 ? 0 : r.handInsert(slot, key, low);
    }

    public long handExtract(RackBlockEntity r, int slot, long n) {
        ItemKey key = r.storage().key(slot);
        if (key == null) {
            return 0;
        }
        long free = r.storage().count(key) - reservedOut(r.storeId(), key);
        return free <= 0 ? 0 : r.handExtract(slot, Math.min(n, free));
    }

    // --- demandes ---

    /** Demande {@code n} objets au Hub, au nom du joueur. Le stock est promis tout de suite. */
    public Asked ask(ServerPlayer player, HubBlockEntity hub, ItemKey key, long n) {
        WarehouseNet net = net(hub);
        if (net == null || net.garages.isEmpty() || net.access(hub.storeId()).isEmpty()) {
            return new Asked(0, Texts.tr("warehouse.status." + hub.status().id()));
        }
        long free = net.stock().getOrDefault(key, 0L) - promised(net).getOrDefault(key, 0L);
        if (free <= 0) {
            return new Asked(0, Texts.tr("warehouse.hub.none"));
        }
        long count = hub.room(key, Math.min(n, free), coming(hub.storeId()));
        if (count <= 0) {
            return new Asked(0, Texts.tr("warehouse.hub.full"));
        }
        Cell from = net.access(hub.storeId()).get(0).cell();
        List<RackBlockEntity> from2 = net.racks.stream().filter(r -> r.storage().count(key) > 0 && net.best(from, r.storeId()) != null)
                .sorted(Comparator.comparingDouble(r -> net.cost(from, net.best(from, r.storeId())))).toList();
        List<Stop> stops = new ArrayList<>();
        long left = count;
        for (RackBlockEntity r : from2) {
            long take = Math.min(left, r.storage().count(key) - reservedOut(r.storeId(), key));
            if (take > 0) {
                stops.add(new Stop(r.storeId(), key, take, true));
                left -= take;
            }
            if (left == 0) {
                break;
            }
        }
        long got = count - left;
        if (got <= 0) {
            return new Asked(0, Texts.tr("warehouse.hub.unreachable"));
        }
        stops.add(new Stop(hub.storeId(), key, got, false));
        data.queue.add(new Trip(UUID.randomUUID(), Trip.Kind.FETCH, player.getUUID(), player.getGameProfile().getName(), key, got, stops));
        data.setDirty();
        return new Asked(got, got < n ? Texts.tr("warehouse.hub.partial", got) : Texts.tr("warehouse.hub.sent"));
    }

    /** Annule une demande que le robot n'a pas encore commencée. */
    public boolean cancel(UUID trip, UUID player) {
        boolean done = data.queue.removeIf(t -> t.id.equals(trip) && player.equals(t.player));
        if (done) {
            data.setDirty();
        }
        return done;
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
        for (Map.Entry<ResourceKey<Level>, Dim> e : dims.entrySet()) {
            Dim d = e.getValue();
            // les limites des Domaines bougent sans prévenir : relu toutes les 30 s
            if ((d.dirty && now != d.builtAt || now - d.builtAt >= 600) && !(d.blocks.isEmpty() && d.nets.isEmpty())) {
                ServerLevel level = server.getLevel(e.getKey());
                if (level != null) {
                    rebuild(level, d, now);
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
                if (be.log().prune(data.ledger)) {
                    be.setChanged();
                }
            }
        }
        for (Porter p : List.copyOf(data.porters.values())) {
            step(p, now);
        }
        if (now % 2 == 0) {
            dims.forEach((k, d) -> doors(server.getLevel(k), d, now));
        }
        if (now % 5 == 0) {
            dims.values().forEach(d -> d.nets.forEach(n -> untangle(n, now)));
        }
        PorterTracks.tick(server, data.porters.values(), now);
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
        for (WarehouseNet n : r.nets()) {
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
            decide(p, net, garage, now);
            tellProblem(p, garage);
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
        if (net != null && net.garages.stream().noneMatch(g -> WarehouseAccess.may(player, g))) {
            WarehouseAccess.refuse(player, "warehouse.denied");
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
        if (s.take()) {
            long n = Math.min(s.count(), be.takeable(s.key()));
            p.held = n > 0 ? s.key() : null;
            if (n > 0) {
                be.apply(data.ledger.begin(be.storeId(), s.key(), -n));
                p.addCargo(s.key(), n);
            }
            if (n < s.count()) {
                t.reducePuts(s.key(), s.count() - n);
            }
            return;
        }
        if (be instanceof HubBlockEntity hub) {
            hub.deliverTo(t.player, now + WarehouseConfig.pickupTicks());
        }
        long n = be.room(s.key(), Math.min(s.count(), p.cargo.getOrDefault(s.key(), 0L)));
        if (n > 0) {
            be.apply(data.ledger.begin(be.storeId(), s.key(), n));
            p.addCargo(s.key(), -n);
        }
        p.held = null;
        if (n < s.count() && be instanceof HubBlockEntity && p.cargo.getOrDefault(s.key(), 0L) > 0) {
            t.stops.add(s.withCount(Math.min(s.count() - n, p.cargo.get(s.key()))));
            p.problem = Porter.Problem.HUB_FULL;
            p.retryAt = now + RETRY;
        }
    }

    private void decide(Porter p, WarehouseNet net, GarageBlockEntity garage, long now) {
        if (p.trip != null && p.trip.stops.isEmpty()) {
            finished(p.trip);
            p.trip = null;
            data.setDirty();
        }
        Cell at = p.cell();
        p.netVersion = net.version;
        if (p.trip == null) {
            p.trip = nextTrip(p, net, at);
            if (p.trip != null) {
                data.setDirty();
            }
        }
        if (p.trip == null) {
            p.problem = p.cargo.isEmpty() ? Porter.Problem.NONE : Porter.Problem.FULL;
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
            return;
        }
        boolean hubFull = !next.take() && stores.get(next.store()) instanceof HubBlockEntity h && h.room(next.key(), 1) == 0;
        p.problem = hubFull ? Porter.Problem.HUB_FULL : Porter.Problem.NONE;
        if (hubFull && p.motion.last().arm() == 1) {
            p.retryAt = now + RETRY; // il est devant : il attend que quelqu'un vide le retrait
            net.traffic.content(p.id);
            return;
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
        return crew(does, d -> t.stops.stream().filter(s -> net.stores.get(s.store()) instanceof RackBlockEntity).allMatch(s -> d.covers(cells(net, s.store()))));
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

    /** Un autre robot est mieux placé pour ce travail : on le lui laisse. */
    private boolean othersCloser(Porter p, WarehouseNet net, List<GarageBlockEntity> crew, UUID store, long now) {
        if (net.access(store).isEmpty()) {
            return false;
        }
        Cell to = net.access(store).get(0).cell();
        double mine = net.seconds(p.cell(), to);
        for (GarageBlockEntity g : crew) {
            Porter q = data.porters.get(g.storeId());
            if (q == null || q == p) {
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
            return stops.isEmpty() ? null : Trip.store(stops);
        }
        for (Trip t : data.queue) {
            if (t.stops.isEmpty() || !net.stores.containsKey(t.stops.get(0).store())) {
                continue;
            }
            List<GarageBlockEntity> crew = crew(net, t);
            if (has(crew, p) && !othersCloser(p, net, crew, t.stops.get(0).store(), now())) {
                data.queue.remove(t);
                return t;
            }
        }
        List<GarageBlockEntity> crew = crew(net.garages, d -> d.does(Trip.Kind.STORE));
        if (!has(crew, p)) {
            return null;
        }
        for (HubBlockEntity hub : net.hubs) {
            Map<ItemKey, Long> in = net.access(hub.storeId()).isEmpty() || !hub.settled(now()) ? Map.of() : unclaimed(hub);
            if (in.isEmpty() || othersCloser(p, net, crew, hub.storeId(), now())) {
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
                return Trip.store(stops);
            }
        }
        return null;
    }

    private static boolean has(List<GarageBlockEntity> crew, Porter p) {
        return crew.stream().anyMatch(g -> g.storeId().equals(p.id));
    }

    /** Ce qui est posé dans le dépôt et qu'aucun robot ne vient déjà chercher. */
    private Map<ItemKey, Long> unclaimed(HubBlockEntity hub) {
        Map<ItemKey, Long> m = hub.deposited();
        m.replaceAll((k, n) -> n - reservedOut(hub.storeId(), k));
        m.values().removeIf(n -> n <= 0);
        return m;
    }

    /** Un dépôt attend mais aucun rack n'a de place. */
    public boolean full(WarehouseNet net, HubBlockEntity hub) {
        if (net.access(hub.storeId()).isEmpty()) {
            return false;
        }
        Room room = new Room(net, net.access(hub.storeId()).get(0).cell(), null);
        return unclaimed(hub).keySet().stream().anyMatch(k -> room.place(k, 1).isEmpty());
    }

    private void finished(Trip t) {
        ServerPlayer player = t.player == null ? null : server.getPlayerList().getPlayer(t.player);
        if (player != null && t.wanted != null) {
            alert(player, true, Texts.tr("warehouse.alert.ready"), Texts.tr("warehouse.alert.items", t.wantedCount, t.wanted.stack(1).getHoverName()), t.wanted.stack(1));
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
