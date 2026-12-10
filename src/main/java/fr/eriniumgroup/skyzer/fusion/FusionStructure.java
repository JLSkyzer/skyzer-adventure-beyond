package fr.eriniumgroup.skyzer.fusion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Cube 3x3x3 de la Fusion : noyau au centre d'une face verticale, tourné vers l'extérieur ; centre vide ; coins et
 * arêtes en carcasse ou cadre ; les cinq autres centres de face accueillent les ports.
 */
public final class FusionStructure {

    public static final int MAX_ITEM_PORTS = 2;

    private FusionStructure() {}

    public record Result(boolean formed, List<BlockPos> wrong, Set<PartKind> missing, List<BlockPos> ports) {
    }

    public static Result validate(Function<BlockPos, PartKind> at, BlockPos core, Direction facing) {
        BlockPos center = core.relative(facing.getOpposite());
        List<BlockPos> wrong = new ArrayList<>();
        List<BlockPos> ports = new ArrayList<>();
        Set<PartKind> missing = EnumSet.of(PartKind.MANA_PORT, PartKind.ENERGY_PORT, PartKind.KINETIC_PORT);
        int itemPorts = 0;
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    BlockPos pos = center.offset(x, y, z);
                    if (pos.equals(core)) {
                        continue;
                    }
                    PartKind kind = at.apply(pos);
                    int axes = Math.abs(x) + Math.abs(y) + Math.abs(z);
                    boolean shell = kind == PartKind.CASING || kind == PartKind.FRAME;
                    boolean ok;
                    if (axes == 0) {
                        ok = kind == PartKind.AIR;
                    } else if (axes == 1 && kind.isPort()) {
                        ok = kind != PartKind.ITEM_PORT || ++itemPorts <= MAX_ITEM_PORTS;
                        if (ok) {
                            ports.add(pos);
                            missing.remove(kind);
                        }
                    } else {
                        ok = shell;
                    }
                    if (!ok) {
                        wrong.add(pos);
                    }
                }
            }
        }
        return new Result(wrong.isEmpty() && missing.isEmpty(), wrong, missing, ports);
    }
}
