package fr.eriniumgroup.skyzer.protection.guard;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.domain.Domain;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import net.minecraft.core.BlockPos;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Refus opposés aux machines : une ligne par Domaine et par source toutes les dix minutes (E5.1). */
public final class GuardLog {

    private static final long QUIET_MILLIS = 600_000L;
    private static final int MAX_KEYS = 4096;
    private static final Map<String, Long> LAST = new ConcurrentHashMap<>();

    private GuardLog() {}

    static void refused(Domain d, DomainAction action, BlockPos pos, String source) {
        long now = System.currentTimeMillis();
        String key = d.id() + "|" + source;
        Long last = LAST.get(key);
        if (last != null && now - last < QUIET_MILLIS) {
            return;
        }
        if (LAST.size() >= MAX_KEYS) {
            LAST.clear();
        }
        LAST.put(key, now);
        SkyzerBeyond.LOGGER.info("[skyzer_beyond] Domaine de {} : {} refusé à {} en {} {} {} ({})",
                d.ownerName(), action.id(), source, pos.getX(), pos.getY(), pos.getZ(), d.dim().location());
    }

    public static void clear() {
        LAST.clear();
    }
}
