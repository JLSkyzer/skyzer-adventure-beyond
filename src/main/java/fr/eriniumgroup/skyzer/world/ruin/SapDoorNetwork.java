package fr.eriniumgroup.skyzer.world.ruin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Une porte est le groupe des blocs {@code sap_door} qui se touchent ; tout est borné et rien ne tourne au tick. */
final class SapDoorNetwork {

    static final int MAX_BLOCKS = 64;
    static final int SOCKET_RADIUS = 3;

    private SapDoorNetwork() {}

    static List<BlockPos> group(Level level, BlockPos start) {
        List<BlockPos> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start.immutable());
        seen.add(start.immutable());
        while (!queue.isEmpty() && out.size() < MAX_BLOCKS) {
            BlockPos pos = queue.poll();
            if (!level.hasChunkAt(pos) || !(level.getBlockState(pos).getBlock() instanceof SapDoorBlock)) {
                continue;
            }
            out.add(pos);
            for (Direction d : Direction.values()) {
                BlockPos next = pos.relative(d);
                if (seen.add(next)) {
                    queue.add(next);
                }
            }
        }
        return out;
    }

    static void setOpen(Level level, List<BlockPos> group, boolean open) {
        for (BlockPos pos : group) {
            BlockState s = level.getBlockState(pos);
            if (s.getBlock() instanceof SapDoorBlock && s.getValue(SapDoorBlock.OPEN) != open) {
                level.setBlock(pos, s.setValue(SapDoorBlock.OPEN, open), Block.UPDATE_ALL);
            }
        }
    }

    /** Positions à portée de socle d'une case. */
    private static Iterable<BlockPos> around(BlockPos pos) {
        return BlockPos.betweenClosed(pos.offset(-SOCKET_RADIUS, -SOCKET_RADIUS, -SOCKET_RADIUS),
                pos.offset(SOCKET_RADIUS, SOCKET_RADIUS, SOCKET_RADIUS));
    }

    /** Un socle à Sève chargé à portée d'un bloc de la porte, ou un signal sur une porte posée par un joueur. */
    static boolean powered(Level level, List<BlockPos> group) {
        for (BlockPos pos : group) {
            BlockState door = level.getBlockState(pos);
            if (door.getBlock() instanceof SapDoorBlock && !door.getValue(SapDoorBlock.NATURAL) && level.hasNeighborSignal(pos)) {
                return true;
            }
        }
        Set<BlockPos> checked = new HashSet<>();
        for (BlockPos pos : group) {
            for (BlockPos near : around(pos)) {
                if (!checked.add(near.immutable()) || !level.hasChunkAt(near)) {
                    continue;
                }
                BlockState s = level.getBlockState(near);
                if (s.getBlock() instanceof SapSocketBlock && s.getValue(SapSocketBlock.CHARGED)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Ouvre toutes les portes à portée d'un socle qui vient de se charger. */
    static void openAround(Level level, BlockPos socket) {
        Set<BlockPos> done = new HashSet<>();
        for (BlockPos near : around(socket)) {
            if (done.contains(near) || !level.hasChunkAt(near)
                    || !(level.getBlockState(near).getBlock() instanceof SapDoorBlock)) {
                continue;
            }
            List<BlockPos> group = group(level, near);
            done.addAll(group);
            setOpen(level, group, true);
        }
    }

    /** Après la chute d'un socle : chaque porte ouverte à portée se revérifiera dans {@code delay} ticks. */
    static void scheduleClose(Level level, BlockPos socket, int delay) {
        Set<BlockPos> done = new HashSet<>();
        for (BlockPos near : around(socket)) {
            if (done.contains(near) || !level.hasChunkAt(near)) {
                continue;
            }
            BlockState s = level.getBlockState(near);
            if (s.getBlock() instanceof SapDoorBlock && s.getValue(SapDoorBlock.OPEN)) {
                done.addAll(group(level, near));
                level.scheduleTick(near.immutable(), s.getBlock(), delay);
            }
        }
    }
}
