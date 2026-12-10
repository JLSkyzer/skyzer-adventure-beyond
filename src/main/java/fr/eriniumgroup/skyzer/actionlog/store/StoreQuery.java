package fr.eriniumgroup.skyzer.actionlog.store;

import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import it.unimi.dsi.fastutil.longs.LongSet;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * Recherche dans le journal. {@code dimId} nul : toutes les dimensions ; {@code regions} nul : toutes les régions ;
 * les bornes de temps sont incluses.
 */
public record StoreQuery(@Nullable String dimId, long fromMillis, long toMillis, @Nullable LongSet regions,
                         Predicate<ActionRecord> filter) {
}
