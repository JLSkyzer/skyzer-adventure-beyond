package fr.eriniumgroup.skyzer.schem;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/** Blocs absents rencontrés dans les {@code .schem} : un seul avertissement par identifiant pour toute la durée du serveur. */
public final class MissingBlocks {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final MissingBlocks SHARED = new MissingBlocks();

    private final Set<String> seen = Collections.synchronizedSet(new LinkedHashSet<>());

    public static MissingBlocks shared() {
        return SHARED;
    }

    /** Vrai la première fois pour cet identifiant (et alors un avertissement est écrit). */
    public boolean report(String blockId, String context) {
        if (!seen.add(blockId)) {
            return false;
        }
        LOGGER.warn("[schem] bloc absent {} dans {} : remplacé par {}", blockId, context, SchemConfig.fallbackId());
        return true;
    }

    public Set<String> seen() {
        synchronized (seen) {
            return Set.copyOf(seen);
        }
    }

    public void clear() {
        seen.clear();
    }
}
