package fr.eriniumgroup.skyzer.warehouse.net;

import fr.eriniumgroup.skyzer.domain.DomainIndex;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlock;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rail.Cell;
import fr.eriniumgroup.skyzer.warehouse.rail.RailMap;
import fr.eriniumgroup.skyzer.warehouse.rail.RailPiece;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Découpe les blocs chargés d'une dimension en Entrepôts. Ne lit jamais un chunk non chargé : elle note ceux qu'elle a
 * touchés du doigt, dont l'arrivée relancera le calcul.
 */
public final class NetBuilder {

    /** @param frontier chunks non chargés au bord d'un câble ou d'un rail */
    public record Result(List<WarehouseNet> nets, LongSet frontier) {}

    private final ServerLevel level;
    private final long version;
    private final Closures closures;
    private final Map<BlockPos, WarehouseBlockEntity> blocks = new HashMap<>();
    private final LongSet frontier = new LongOpenHashSet();
    /** Blocs laissés hors de l'Entrepôt d'un autre joueur, et qui partage avec qui. */
    private final Set<UUID> strangers = new HashSet<>();
    private final Map<Map.Entry<UUID, UUID>, Boolean> links = new HashMap<>();
    /** Le réseau en cours touche un chunk non chargé. */
    private boolean cut;

    private NetBuilder(ServerLevel level, long version, Collection<WarehouseBlockEntity> loaded) {
        this.level = level;
        this.version = version;
        this.closures = Closures.of(level);
        loaded.forEach(be -> blocks.put(be.getBlockPos(), be));
    }

    public static Result build(ServerLevel level, long version, Collection<WarehouseBlockEntity> loaded) {
        return build(level, version, loaded, loaded);
    }

    /** @param seeds blocs dont on veut l'Entrepôt */
    public static Result build(ServerLevel level, long version, Collection<WarehouseBlockEntity> loaded, Collection<WarehouseBlockEntity> seeds) {
        return new NetBuilder(level, version, loaded).run(seeds);
    }

    private Result run(Collection<WarehouseBlockEntity> seeds) {
        List<WarehouseNet> nets = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        for (WarehouseBlockEntity seed : seeds) {
            BlockPos start = seed.getBlockPos();
            while (seed.wired() && !seen.contains(start)) { // laissé de côté par un autre joueur : il repart avec ce qui reste
                WarehouseNet net = component(start, seen);
                rails(net);
                serve(net);
                net.cut = cut;
                nets.add(net);
            }
        }
        return new Result(nets, frontier);
    }

    /** Tout ce qui se touche. En terrain libre, celui qui a le plus de blocs garde le câble, et les inconnus restent dehors. */
    private WarehouseNet component(BlockPos start, Set<BlockPos> seen) {
        Set<BlockPos> found = new HashSet<>();
        WarehouseNet net = walk(start, seen, found, null);
        if (DomainIndex.ownerAt(level.dimension(), start) == null) {
            Map<UUID, Integer> owners = new HashMap<>();
            net.stores.values().stream().map(WarehouseBlockEntity::owner).filter(Objects::nonNull).forEach(o -> owners.merge(o, 1, Integer::sum));
            UUID main = owners.keySet().stream().max(Comparator.comparingInt((UUID o) -> owners.entrySet().stream().filter(e -> linked(o, e.getKey())).mapToInt(Map.Entry::getValue).sum())
                    .thenComparing(Comparator.naturalOrder())).orElse(null);
            if (owners.keySet().stream().anyMatch(o -> !linked(main, o))) {
                found.clear();
                net.stores.values().stream().filter(be -> be.owner() != null && !linked(main, be.owner())).forEach(be -> strangers.add(be.storeId()));
                net = walk(net.stores.values().stream().filter(be -> main.equals(be.owner())).findFirst().orElseThrow().getBlockPos(), seen, found, main);
            }
        }
        seen.addAll(found);
        return net;
    }

    /** @param main ne prend que les blocs de ce joueur et des siens ; {@code null} : tous */
    private WarehouseNet walk(BlockPos start, Set<BlockPos> seen, Set<BlockPos> found, @Nullable UUID main) {
        WarehouseNet net = new WarehouseNet(version);
        cut = false;
        ArrayDeque<BlockPos> todo = new ArrayDeque<>(List.of(start));
        found.add(start);
        while (!todo.isEmpty()) {
            BlockPos p = todo.poll();
            WarehouseBlockEntity be = blocks.get(p);
            if (be != null) {
                net.add(be);
            }
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (!seen.contains(n) && !found.contains(n) && readable(n) && CableBlock.joins(level, n) && !closures.closed(p, d) && !apart(p, n)) {
                    WarehouseBlockEntity next = main == null ? null : blocks.get(n);
                    if (next == null || next.owner() == null || linked(main, next.owner())) {
                        found.add(n);
                        todo.add(n);
                    }
                }
            }
        }
        return net;
    }

    private boolean linked(UUID a, UUID b) {
        return a.equals(b) || links.computeIfAbsent(a.compareTo(b) < 0 ? Map.entry(a, b) : Map.entry(b, a), e -> WarehouseAccess.linked(level.getServer(), e.getKey(), e.getValue()));
    }

    private boolean readable(BlockPos p) {
        if (level.isOutsideBuildHeight(p)) {
            return false;
        }
        if (!level.isLoaded(p)) {
            frontier.add(ChunkPos.asLong(p));
            cut = true;
            return false;
        }
        return true;
    }

    /** Une limite de Domaine passe entre ces blocs. Regardée dans les deux sens : un inconnu ne se branche pas du dehors. */
    private boolean apart(BlockPos a, BlockPos b) {
        return TerrainGuard.crosses(level, a, b) || TerrainGuard.crosses(level, b, a);
    }

    private void rails(WarehouseNet net) {
        Map<Cell, RailMap.Shape> cells = new HashMap<>();
        Map<Cell, Cell> docks = new HashMap<>();
        ArrayDeque<BlockPos> todo = new ArrayDeque<>();
        for (GarageBlockEntity g : net.garages) {
            BlockPos door = g.getBlockPos().relative(g.getBlockState().getValue(GarageBlock.FACING));
            RailMap.Shape s = readable(door) ? RailPiece.at(level, door) : null;
            if (s != null && RailMap.meets(WarehouseNet.cell(g.getBlockPos()), RailMap.Shape.FLAT, WarehouseNet.cell(door), s)
                    && !apart(g.getBlockPos(), door)) {
                docks.put(WarehouseNet.cell(g.getBlockPos()), WarehouseNet.cell(door));
                if (cells.put(WarehouseNet.cell(door), s) == null) {
                    todo.add(door);
                }
            }
        }
        while (!todo.isEmpty()) {
            BlockPos p = todo.poll();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (int dy = -1; dy <= 1; dy++) {
                    follow(p, p.relative(d).above(dy), cells, todo);
                }
            }
            follow(p, p.above(), cells, todo);
            follow(p, p.below(), cells, todo);
        }
        net.rails = new RailMap(cells, docks);
    }

    private void follow(BlockPos from, BlockPos n, Map<Cell, RailMap.Shape> cells, ArrayDeque<BlockPos> todo) {
        if (cells.containsKey(WarehouseNet.cell(n)) || !readable(n)) {
            return;
        }
        Direction side = Direction.fromDelta(n.getX() - from.getX(), n.getY() - from.getY(), n.getZ() - from.getZ());
        if (side != null && closures.closed(from, side)) {
            return;
        }
        RailMap.Shape s = RailPiece.at(level, n);
        if (s != null && s.up() >= 0 && !free(level, n.above())) {
            return; // le robot se cognerait la tête en montant
        }
        if (s != null && RailMap.meets(WarehouseNet.cell(from), cells.get(WarehouseNet.cell(from)), WarehouseNet.cell(n), s) && !apart(from, n)) {
            cells.put(WarehouseNet.cell(n), s);
            todo.add(n);
        }
    }

    /** Pour chaque rail, les blocs touchés par sa colonne libre, des quatre côtés où il n'y a pas de rail. */
    private void serve(WarehouseNet net) {
        Set<Cell> round = new HashSet<>();
        net.garages.stream().map(g -> WarehouseNet.cell(g.getBlockPos())).filter(net.rails::isDock).forEach(g -> round.addAll(net.rails.roundTrip(g)));
        Set<UUID> noReturn = new HashSet<>();
        for (Cell c : net.rails.cells()) {
            if (!net.rails.serves(c)) {
                continue;
            }
            net.tops.put(c, WarehouseNet.MAX_LEVEL + 1);
            for (int h = 0; h <= WarehouseNet.MAX_LEVEL; h++) {
                BlockPos at = WarehouseNet.pos(c.up(h));
                if (h > 0 && !free(level, at)) {
                    net.tops.put(c, h);
                    break;
                }
                for (int d = 0; d < 4; d++) {
                    if (net.rails.has(c.step(d))) {
                        continue;
                    }
                    WarehouseBlockEntity be = blocks.get(WarehouseNet.pos(c.step(d).up(h)));
                    if (be != null && !(be instanceof GarageBlockEntity) && net.stores.get(be.storeId()) == be) {
                        if (round.contains(c)) {
                            net.addAccess(be.storeId(), new WarehouseNet.Access(c, d, h));
                        } else {
                            noReturn.add(be.storeId());
                        }
                    }
                }
            }
        }
        for (WarehouseBlockEntity be : net.stores.values()) {
            BlockStatus s = status(net, be);
            be.setStatus(s == BlockStatus.OUT_OF_REACH && noReturn.contains(be.storeId()) ? BlockStatus.NO_RETURN : s);
        }
    }

    /** Le mât passe-t-il par ce bloc ? */
    public static boolean free(Level level, BlockPos p) {
        if (level.isOutsideBuildHeight(p)) {
            return false;
        }
        BlockState s = level.getBlockState(p);
        return !(s.getBlock() instanceof RailPiece) && s.getCollisionShape(level, p).isEmpty();
    }

    private BlockStatus status(WarehouseNet net, WarehouseBlockEntity be) {
        if (be instanceof GarageBlockEntity g) {
            return !net.rails.isDock(WarehouseNet.cell(g.getBlockPos())) ? BlockStatus.NO_RAIL : BlockStatus.OK;
        }
        if (net.garages.isEmpty()) {
            return strangers.contains(be.storeId()) ? BlockStatus.STRANGER : BlockStatus.NO_DATA;
        }
        if (!be.needsRail() || !net.access(be.storeId()).isEmpty()) {
            return BlockStatus.OK;
        }
        return railBelow(be.getBlockPos()) ? BlockStatus.OUT_OF_REACH : BlockStatus.NO_RAIL;
    }

    /** Un rail longe la colonne, mais trop bas ou derrière un obstacle. */
    private boolean railBelow(BlockPos p) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos.MutableBlockPos m = p.relative(d).mutable();
            if (!level.isLoaded(m)) {
                continue;
            }
            for (int i = 0; i < 32 && !level.isOutsideBuildHeight(m); i++, m.move(Direction.DOWN)) {
                if (RailPiece.at(level, m) != null) {
                    return true;
                }
            }
        }
        return false;
    }
}
