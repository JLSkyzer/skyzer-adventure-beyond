package fr.eriniumgroup.skyzer.warehouse.net;

import fr.eriniumgroup.skyzer.warehouse.rail.RailPiece;
import it.unimi.dsi.fastutil.longs.Long2ByteMap;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.function.BiConsumer;

/** Côtés qu'un joueur a fermés entre deux blocs qui se touchent : ni données ni robots n'y passent. Le serveur seul les connaît. */
public final class Closures extends SavedData {

    /** Bloc → un bit par direction ; toujours noté des deux côtés. */
    private final Long2ByteMap sides = new Long2ByteOpenHashMap();

    public static Closures of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(Closures::load, Closures::new, "skyzer_warehouse_sides");
    }

    private static Closures load(CompoundTag tag) {
        Closures c = new Closures();
        long[] at = tag.getLongArray("At");
        byte[] masks = tag.getByteArray("Sides");
        for (int i = 0; i < Math.min(at.length, masks.length); i++) {
            c.sides.put(at[i], masks[i]);
        }
        return c;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLongArray("At", sides.keySet().toLongArray());
        tag.putByteArray("Sides", sides.values().toByteArray());
        return tag;
    }

    /** Toujours faux côté client. */
    public static boolean closed(BlockGetter level, BlockPos pos, Direction d) {
        return level instanceof ServerLevel sl && of(sl).closed(pos, d);
    }

    public boolean closed(BlockPos pos, Direction d) {
        return (sides.get(pos.asLong()) >> d.ordinal() & 1) != 0;
    }

    private void set(BlockPos pos, Direction d, boolean on) {
        int bit = 1 << d.ordinal(), was = sides.get(pos.asLong()), now = on ? was | bit : was & ~bit;
        if (now == 0) {
            sides.remove(pos.asLong());
        } else {
            sides.put(pos.asLong(), (byte) now);
        }
        setDirty();
    }

    private static boolean links(BlockGetter level, BlockPos pos, BlockPos to) {
        BlockState a = level.getBlockState(pos), b = level.getBlockState(to);
        return a.getBlock() instanceof DataNode x && b.getBlock() instanceof DataNode y && x.carriesData(a) && y.carriesData(b)
                || a.getBlock() instanceof RailPiece && b.getBlock() instanceof RailPiece;
    }

    /** Ce côté peut se fermer ou se rouvrir : un voisin s'y branche. */
    public boolean has(BlockGetter level, BlockPos pos, Direction d) {
        return closed(pos, d) || links(level, pos, pos.relative(d));
    }

    /** Ferme ce côté, ou le rouvre. Rend vrai s'il est maintenant fermé. */
    public boolean toggle(ServerLevel level, BlockPos pos, Direction d) {
        boolean close = !closed(pos, d);
        BlockPos to = pos.relative(d);
        set(pos, d, close);
        set(to, d.getOpposite(), close);
        join(level, pos, d);
        join(level, to, d.getOpposite());
        return close;
    }

    /** Refait le raccord visible de ce côté. */
    private static void join(ServerLevel level, BlockPos pos, Direction d) {
        BlockState s = level.getBlockState(pos), now = s.updateShape(d, level.getBlockState(pos.relative(d)), level, pos, pos.relative(d));
        if (now != s && now.is(s.getBlock())) {
            level.setBlock(pos, now, Block.UPDATE_CLIENTS);
        }
    }

    /** Le bloc a changé : s'il ne conduit plus rien, ses côtés fermés s'oublient. */
    public void forget(ServerLevel level, BlockPos pos) {
        if (sides.get(pos.asLong()) != 0 && !(level.getBlockState(pos).getBlock() instanceof DataNode)) {
            for (Direction d : Direction.values()) {
                if (closed(pos, d)) {
                    set(pos, d, false);
                    set(pos.relative(d), d.getOpposite(), false);
                }
            }
        }
    }

    /** Côtés fermés autour d'ici, une fois chacun. */
    public void near(BlockPos at, int radius, BiConsumer<BlockPos, Direction> to) {
        for (Long2ByteMap.Entry e : sides.long2ByteEntrySet()) {
            BlockPos p = BlockPos.of(e.getLongKey());
            if (p.closerThan(at, radius)) {
                for (Direction d : Direction.values()) {
                    if (d.getAxisDirection() == Direction.AxisDirection.POSITIVE && (e.getByteValue() >> d.ordinal() & 1) != 0) {
                        to.accept(p, d);
                    }
                }
            }
        }
    }
}
