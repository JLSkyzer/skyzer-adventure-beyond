package fr.eriniumgroup.skyzer.schem;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import org.slf4j.Logger;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Gestionnaires des marqueurs {@code SkyzerMarqueurs} par type. */
public final class SchemMarkers {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<String, SchemMarkerHandler> HANDLERS = new ConcurrentHashMap<>();
    private static final Set<String> UNKNOWN_WARNED = ConcurrentHashMap.newKeySet();

    private SchemMarkers() {}

    /** Double enregistrement d'un même type : {@link IllegalStateException}. */
    public static void register(String type, SchemMarkerHandler handler) {
        if (HANDLERS.putIfAbsent(type, handler) != null) {
            throw new IllegalStateException("marqueur déjà enregistré : " + type);
        }
    }

    public static boolean isRegistered(String name) {
        return HANDLERS.containsKey(name);
    }

    /** Appelle le gestionnaire du type ; un type inconnu n'écrit qu'un avertissement. */
    public static void apply(SchemMarker marker, WorldGenLevel level, BlockPos worldPos, Rotation rotation, RandomSource random) {
        SchemMarkerHandler h = HANDLERS.get(marker.type());
        if (h == null) {
            if (UNKNOWN_WARNED.add(marker.type())) {
                LOGGER.warn("[schem] marqueur inconnu « {} » ignoré", marker.type());
            }
            return;
        }
        CompoundTag data = marker.data() == null ? new CompoundTag() : marker.data();
        h.apply(level, worldPos, rotation, data, random);
    }
}
