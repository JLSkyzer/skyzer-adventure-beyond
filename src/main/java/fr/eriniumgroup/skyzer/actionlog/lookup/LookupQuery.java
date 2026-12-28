package fr.eriniumgroup.skyzer.actionlog.lookup;

import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import fr.eriniumgroup.skyzer.actionlog.ActionType;
import fr.eriniumgroup.skyzer.actionlog.Regions;
import fr.eriniumgroup.skyzer.actionlog.store.StoreQuery;
import fr.eriniumgroup.skyzer.core.text.Durations;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.Set;

/**
 * Paramètres de {@code /skz lookup}, à la façon de CoreProtect : {@code u:<joueur> r:<rayon> t:<durée> a:<actions> i:<objet>},
 * dans n'importe quel ordre, au moins {@code u:}, {@code r:}, {@code a:} ou {@code i:} (un morceau de l'identifiant). {@code radius} vaut -1 sans {@code r:} ;
 * {@code actions} vide vaut toutes.
 */
public record LookupQuery(@Nullable String player, int radius, long sinceMillis, Set<ActionType> actions, @Nullable String item) {

    /** Soit la requête, soit la clé de traduction de l'erreur. */
    public record Result(@Nullable LookupQuery query, @Nullable String errorKey) {}

    private static final String ERROR = "skyzer_beyond.actionlog.lookup.";

    public static Result parse(String args, long defaultSinceMillis, int maxRadius) {
        String player = null;
        String item = null;
        int radius = -1;
        long since = defaultSinceMillis;
        Set<ActionType> actions = EnumSet.noneOf(ActionType.class);
        for (String token : args.trim().split("\\s+")) {
            if (token.length() < 3 || token.charAt(1) != ':') {
                return error("bad_token");
            }
            String value = token.substring(2);
            switch (token.substring(0, 1).toLowerCase(Locale.ROOT)) {
                case "u" -> player = value;
                case "i" -> item = value.toLowerCase(Locale.ROOT);
                case "r" -> {
                    try {
                        radius = Integer.parseInt(value);
                    } catch (NumberFormatException e) {
                        return error("bad_radius");
                    }
                    if (radius < 0) {
                        return error("bad_radius");
                    }
                    if (radius > maxRadius) {
                        return error("radius_too_large");
                    }
                }
                case "t" -> {
                    OptionalLong d = Durations.parse(value);
                    if (d.isEmpty()) {
                        return error("bad_time");
                    }
                    since = d.getAsLong();
                }
                case "a" -> {
                    Set<ActionType> found = ActionType.parseAliases(value);
                    if (found.isEmpty()) {
                        return error("bad_action");
                    }
                    actions.addAll(found);
                }
                default -> {
                    return error("bad_token");
                }
            }
        }
        if (player == null && item == null && radius < 0 && actions.isEmpty()) {
            return error("need_filter");
        }
        return new Result(new LookupQuery(player, radius, since, actions, item), null);
    }

    private static Result error(String key) {
        return new Result(null, ERROR + key);
    }

    /** {@code dimId} nul : toutes les dimensions ; {@code center} n'est utilisé qu'avec un rayon. */
    public StoreQuery toStoreQuery(@Nullable String dimId, @Nullable BlockPos center, long now) {
        LongSet regions = radius >= 0 && center != null ? Regions.keysAround(center.getX(), center.getZ(), radius) : null;
        // Une minute de marge : une action en file au moment de la recherche peut être datée après « maintenant ».
        return new StoreQuery(dimId, now - sinceMillis, now + 60_000, regions, r -> matches(r, center));
    }

    private boolean matches(ActionRecord r, @Nullable BlockPos center) {
        if (player != null && !r.actor().equalsIgnoreCase(player)) {
            return false;
        }
        if (!actions.isEmpty() && !actions.contains(r.type())) {
            return false;
        }
        if (item != null && (r.type() == ActionType.STAFF_COMMAND || r.type() == ActionType.PLAYER_DEATH || !r.target().contains(item))) {
            return false;
        }
        return radius < 0 || center == null || Math.abs(r.x() - center.getX()) <= radius
                && Math.abs(r.y() - center.getY()) <= radius && Math.abs(r.z() - center.getZ()) <= radius;
    }
}
