package fr.eriniumgroup.skyzer.spawn.markers;

import fr.eriniumgroup.skyzer.schem.MissingBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Remplace, une fois la pose du spawn terminée, les blocs-repères du {@code .schem} (lodestones) par les blocs et entités du mod.
 * Un repère dont le bloc n'existe pas (jalon pas encore livré) laisse le repère en place et n'écrit qu'un avertissement.
 * Les ouvertures d'arche (remplissage) et les statues de Sentinelles sont complétées par les tâches 16 et 18.
 */
public final class SpawnMarkers {

    private static final Pattern ORDER = Pattern.compile("\\((seve|engrenage|etoiles)\\)");

    private SpawnMarkers() {}

    /** Clé : position du repère relative au centre (identité seulement, la pose appelle chaque rappel une fois). */
    public static Map<BlockPos, Consumer<ServerLevel>> build(BlockPos anchor, List<Reperes.Repere> reperes) {
        Map<BlockPos, Consumer<ServerLevel>> out = new HashMap<>();
        for (Reperes.Repere r : reperes) {
            if (!r.bloc().startsWith("skyzer_beyond:")) {
                continue; // point_apparition et musique_taverne : le bloc du .schem reste
            }
            out.put(r.pos(), level -> apply(level, anchor.offset(r.pos()), r));
        }
        return out;
    }

    static void apply(ServerLevel level, BlockPos at, Reperes.Repere r) {
        ResourceLocation id = new ResourceLocation(r.bloc());
        if (id.getPath().equals("pantheon") && BuiltInRegistries.BLOCK.containsKey(id)) {
            fr.eriniumgroup.skyzer.spawn.board.PantheonBlock.build(level, at, facing(r));
            return;
        }
        if (BuiltInRegistries.BLOCK.containsKey(id)) {
            level.setBlock(at, orient(BuiltInRegistries.BLOCK.get(id), r, at), 3);
            if (id.getPath().equals("arche_voyage")) {
                fillArch(level, at, BuiltInRegistries.BLOCK.get(id));
            }
            return;
        }
        Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.getOptional(id);
        if (type.isPresent() && (id.getPath().equals("sentinelle") || id.getPath().equals("aubergiste"))) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            // régénération : l'ancienne entité laisse sa place, sinon elles s'empilent
            level.getEntities(type.get(), new AABB(at).inflate(3, 4, 3), old -> true).forEach(Entity::discard);
            var e = type.get().spawn(level, at, MobSpawnType.STRUCTURE);
            if (e != null) {
                e.setYRot(id.getPath().equals("aubergiste") ? 0f : r.facing() != null ? r.facing().toYRot() : facingOutward(r.pos()).toYRot());
            }
            return;
        }
        MissingBlocks.shared().report(r.bloc(), "reperes.json");
    }

    /** Ouverture de l'arche : x − 1..x + 1, y 1..7 (sol = 0) au z du repère, en blocs {@code core=false} de la même id. */
    private static void fillArch(ServerLevel level, BlockPos core, Block block) {
        if (!block.defaultBlockState().hasProperty(fr.eriniumgroup.skyzer.spawn.block.ArcheVoyageBlock.CORE)) {
            return;
        }
        BlockState filler = block.defaultBlockState().setValue(fr.eriniumgroup.skyzer.spawn.block.ArcheVoyageBlock.CORE, false);
        int groundY = core.getY() - 1; // le repère de l'arche est en y = 1 (sol = 0) : l'ouverture couvre y 1..7
        for (int dx = -1; dx <= 1; dx++) {
            for (int y = groundY + 1; y <= groundY + 7; y++) {
                BlockPos p = new BlockPos(core.getX() + dx, y, core.getZ());
                if (!p.equals(core)) {
                    level.setBlock(p, filler, 3);
                }
            }
        }
    }

    private static BlockState orient(Block block, Reperes.Repere r, BlockPos at) {
        BlockState s = block.defaultBlockState();
        if (s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            s = s.setValue(BlockStateProperties.HORIZONTAL_FACING, facing(r));
        }
        Matcher m = ORDER.matcher(r.note());
        if (r.bloc().endsWith("plaque_ordre") && m.find()) {
            for (Property<?> p : s.getProperties()) {
                if (p.getName().equals("order")) {
                    s = withValue(s, p, m.group(1));
                }
            }
        }
        return s;
    }

    private static <T extends Comparable<T>> BlockState withValue(BlockState s, Property<T> p, String name) {
        return p.getValue(name).map(v -> s.setValue(p, v)).orElse(s);
    }

    /** Le côté écrit dans {@code reperes.json}, sinon la place centrale. */
    static Direction facing(Reperes.Repere r) {
        return r.facing() != null ? r.facing() : towardsCentre(r.pos());
    }

    /** Direction horizontale du repère vers la place centrale (0, 0), axe dominant. */
    static Direction towardsCentre(BlockPos rel) {
        return Math.abs(rel.getX()) > Math.abs(rel.getZ())
                ? (rel.getX() > 0 ? Direction.WEST : Direction.EAST)
                : (rel.getZ() > 0 ? Direction.NORTH : Direction.SOUTH);
    }

    static Direction facingOutward(BlockPos rel) {
        return towardsCentre(rel).getOpposite();
    }
}
