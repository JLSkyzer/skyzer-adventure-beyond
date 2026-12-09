package fr.eriniumgroup.skyzer.schem;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;

import java.util.Map;
import java.util.function.Consumer;

/**
 * Réglages d'une pose précise. Les clés de {@code markers} sont des positions relatives au coin du fichier (avant décalage, rotation
 * et miroir), comme celles des blocs à données ; chaque rappel est appelé une fois la pose terminée.
 */
public record PlaceSettings(Rotation rotation, Mirror mirror, TerrainMode terrain, Map<BlockPos, Consumer<ServerLevel>> markers) {

    public static final PlaceSettings DEFAULT = new PlaceSettings(Rotation.NONE, Mirror.NONE, TerrainMode.NONE, Map.of());

    public PlaceSettings {
        markers = Map.copyOf(markers);
    }
}
