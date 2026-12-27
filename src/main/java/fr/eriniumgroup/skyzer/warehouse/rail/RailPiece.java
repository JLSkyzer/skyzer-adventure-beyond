package fr.eriniumgroup.skyzer.warehouse.rail;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Un bloc sur lequel roulent les robots. */
public interface RailPiece {

    /** Sa forme, ou {@code null} si ce bloc-là n'en est pas la partie roulante. */
    @Nullable
    RailMap.Shape shape(BlockState state);

    @Nullable
    static RailMap.Shape at(BlockGetter level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.getBlock() instanceof RailPiece r ? r.shape(s) : null;
    }

    static Cell cell(BlockPos p) {
        return new Cell(p.getX(), p.getY(), p.getZ());
    }

    /** Un robot passe-t-il d'une pièce de cette forme à celle d'à côté, de plain-pied ou par une pente ? */
    static boolean leads(BlockGetter level, BlockPos pos, RailMap.Shape shape, Direction d) {
        for (int dy = -1; dy <= 1; dy++) {
            BlockPos n = pos.relative(d).above(dy);
            RailMap.Shape s = at(level, n);
            if (s != null && RailMap.meets(cell(pos), shape, cell(n), s)) {
                return true;
            }
        }
        return false;
    }
}
