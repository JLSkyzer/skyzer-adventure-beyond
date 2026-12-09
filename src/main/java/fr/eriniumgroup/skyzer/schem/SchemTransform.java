package fr.eriniumgroup.skyzer.schem;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Rotation et miroir d'un {@code .schem} autour de l'ancre (0, 0, 0) du repère ; miroir avant rotation, comme {@code StructureTemplate}. */
public final class SchemTransform {

    private SchemTransform() {}

    public static BlockPos apply(BlockPos rel, Rotation r, Mirror m) {
        int x = rel.getX(), z = rel.getZ();
        switch (m) {
            case LEFT_RIGHT -> z = -z;
            case FRONT_BACK -> x = -x;
            default -> { }
        }
        return switch (r) {
            case CLOCKWISE_90 -> new BlockPos(-z, rel.getY(), x);
            case CLOCKWISE_180 -> new BlockPos(-x, rel.getY(), -z);
            case COUNTERCLOCKWISE_90 -> new BlockPos(z, rel.getY(), -x);
            default -> new BlockPos(x, rel.getY(), z);
        };
    }

    /** Même transformation pour une position fractionnaire (entités). */
    public static net.minecraft.world.phys.Vec3 apply(net.minecraft.world.phys.Vec3 rel, Rotation r, Mirror m) {
        double x = rel.x, z = rel.z;
        switch (m) {
            case LEFT_RIGHT -> z = -z;
            case FRONT_BACK -> x = -x;
            default -> { }
        }
        return switch (r) {
            case CLOCKWISE_90 -> new net.minecraft.world.phys.Vec3(-z, rel.y, x);
            case CLOCKWISE_180 -> new net.minecraft.world.phys.Vec3(-x, rel.y, -z);
            case COUNTERCLOCKWISE_90 -> new net.minecraft.world.phys.Vec3(z, rel.y, -x);
            default -> new net.minecraft.world.phys.Vec3(x, rel.y, z);
        };
    }

    /** Boîte occupée dans le monde quand la structure est posée avec son origine (point de repère après {@code Offset}) en {@code anchor}. */
    public static BoundingBox bounds(SchemFile f, BlockPos anchor, Rotation r, Mirror m) {
        BlockPos o = f.offset();
        BlockPos a = apply(new BlockPos(o.getX(), o.getY(), o.getZ()), r, m);
        BlockPos b = apply(new BlockPos(o.getX() + f.width() - 1, o.getY() + f.height() - 1, o.getZ() + f.length() - 1), r, m);
        return new BoundingBox(
                anchor.getX() + Math.min(a.getX(), b.getX()), anchor.getY() + o.getY(), anchor.getZ() + Math.min(a.getZ(), b.getZ()),
                anchor.getX() + Math.max(a.getX(), b.getX()), anchor.getY() + o.getY() + f.height() - 1, anchor.getZ() + Math.max(a.getZ(), b.getZ()));
    }
}
