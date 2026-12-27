package fr.eriniumgroup.skyzer.warehouse;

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

    /** Ce que la dimension contient de chargé. */
    private static final class Dim {
        final Map<BlockPos, WarehouseBlockEntity> blocks = new HashMap<>();
        final Map<UUID, WarehouseNet> netOf = new HashMap<>();
        List<WarehouseNet> nets = List.of();
        LongSet frontier = LongSets.EMPTY_SET;
        /** Colonnes (x, z) où passe un rail : écarte vite les changements de blocs sans intérêt. */
        final LongOpenHashSet columns = new LongOpenHashSet();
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

        Room(WarehouseNet net, Cell from) {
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
                if (a != null) {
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

    /** Attente estimée d'une tournée depuis cette case, en secondes. */
    public double estimate(WarehouseNet net, Trip t, Cell from, boolean slow) {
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
        for (WarehouseNet n : r.nets()) {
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
        if (net.lead() != garage) {
            p.problem = Porter.Problem.SECOND_ROBOT;
            return;
        }
        if (now < p.motion.end()) {
            if (p.netVersion != net.version) {
                p.netVersion = net.version;
                checkRails(p, net, now);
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

    /** La voie a changé pendant qu'il roulait : si une case devant lui a disparu, il s'arrête à la première qui tient. */
    private void checkRails(Porter p, WarehouseNet net, long now) {
        Cell last = null;
        boolean broken = false;
        for (long t = now; t <= p.motion.end() && !broken; t++) {
            Cell c = Porter.cellOf(p.motion.at(t));
            broken = !c.equals(last) && !net.rails.has(c);
            last = broken ? last : c;
        }
        if (!broken) {
            return;
        }
        Pose pose = p.motion.at(now);
        Cell here = Porter.cellOf(pose);
        p.target = null;
        p.start(new MotionPlanner(pose, 1).settle(here).build(now));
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
            return;
        }
        boolean hubFull = !next.take() && stores.get(next.store()) instanceof HubBlockEntity h && h.room(next.key(), 1) == 0;
        p.problem = hubFull ? Porter.Problem.HUB_FULL : Porter.Problem.NONE;
        if (hubFull && p.motion.last().arm() == 1) {
            p.retryAt = now + RETRY; // il est devant : il attend que quelqu'un vide le retrait
            return;
        }
        go(p, net, garage, net.best(at, next.store()), next, now);
    }

    private void go(Porter p, WarehouseNet net, GarageBlockEntity garage, WarehouseNet.Access a, Stop stop, long now) {
        List<Cell> path = net.rails.path(p.cell(), a.cell());
        if (path.isEmpty()) {
            p.problem = Porter.Problem.NO_PATH;
            p.retryAt = now + RETRY;
            return;
        }
        long cost = (long) (path.size() - 1) * WarehouseConfig.energyPerBlock()
                + (long) (Math.abs(a.level() - p.motion.last().mast())) * WarehouseConfig.energyPerLevel() + WarehouseConfig.energyPerGesture();
        pay(p, net, garage, cost);
        p.target = stop;
        p.start(new MotionPlanner(p.motion.last(), p.slow ? WarehouseConfig.slowFactor() : 1).retract().roll(path, net.rails)
                .mast(a.level(), MotionPlanner.yaw(a.dir())).extend().build(now));
    }

    private void goHome(Porter p, WarehouseNet net, GarageBlockEntity garage, long now) {
        Cell home = WarehouseNet.cell(garage.getBlockPos());
        List<Cell> path = net.rails.path(p.cell(), home);
        if (path.size() < 2 && p.motion.last().arm() == 0) {
            p.held = null;
            return;
        }
        pay(p, net, garage, (long) Math.max(0, path.size() - 1) * WarehouseConfig.energyPerBlock());
        p.start(new MotionPlanner(p.motion.last(), p.slow ? WarehouseConfig.slowFactor() : 1).retract().roll(path, net.rails).build(now));
    }

    @Nullable
    private Trip nextTrip(Porter p, WarehouseNet net, Cell at) {
        if (!p.cargo.isEmpty()) {
            Room room = new Room(net, at);
            List<Stop> stops = new ArrayList<>();
            p.cargo.forEach((k, n) -> stops.addAll(room.place(k, n)));
            return stops.isEmpty() ? null : Trip.store(stops);
        }
        for (Trip t : data.queue) {
            if (!t.stops.isEmpty() && net.stores.containsKey(t.stops.get(0).store())) {
                data.queue.remove(t);
                return t;
            }
        }
        for (HubBlockEntity hub : net.hubs) {
            Map<ItemKey, Long> in = net.access(hub.storeId()).isEmpty() || !hub.settled(now()) ? Map.of() : hub.deposited();
            if (in.isEmpty()) {
                continue;
            }
            Room room = new Room(net, net.access(hub.storeId()).get(0).cell());
            List<Stop> stops = new ArrayList<>();
            in.forEach((k, n) -> {
                List<Stop> puts = room.place(k, n);
                long placed = puts.stream().mapToLong(Stop::count).sum();
                if (placed > 0) {
                    stops.add(new Stop(hub.storeId(), k, placed, true));
                    stops.addAll(puts);
                }
            });
            if (!stops.isEmpty()) {
                return Trip.store(stops);
            }
        }
        return null;
    }

    /** Un dépôt attend mais aucun rack n'a de place. */
    public boolean full(WarehouseNet net, HubBlockEntity hub) {
        if (net.access(hub.storeId()).isEmpty()) {
            return false;
        }
        Room room = new Room(net, net.access(hub.storeId()).get(0).cell());
        return hub.deposited().keySet().stream().anyMatch(k -> room.place(k, 1).isEmpty());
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
    private void pay(Porter p, WarehouseNet net, GarageBlockEntity garage, long cost) {
        boolean slow = !net.spend(cost);
        if (slow != p.slow && garage.getLevel() != null) {
            garage.getLevel().playSound(null, garage.getBlockPos(), (slow ? WarehouseSounds.GARAGE_STOP : WarehouseSounds.GARAGE_START).get(), SoundSource.BLOCKS, 1F, 1F);
        }
        p.slow = slow;
    }

    public Component describe(GarageBlockEntity g) {
        Porter p = data.porters.get(g.storeId());
        Component state = g.status() != fr.eriniumgroup.skyzer.warehouse.net.BlockStatus.OK ? Texts.tr("warehouse.status." + g.status().id())
                : p == null || p.problem == Porter.Problem.NONE ? Texts.tr(p != null && p.trip != null ? "warehouse.robot.working" : "warehouse.robot.idle")
                : Texts.tr("warehouse.problem." + p.problem.name().toLowerCase(java.util.Locale.ROOT));
        return Texts.tr("warehouse.garage.info", String.format("%,d", g.energy()), String.format("%,d", g.capacity()), state);
    }
}
