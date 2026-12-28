package fr.eriniumgroup.skyzer.contracts.gen;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/** Listes noires et mots interdits (§11.2). Ordre des tests : id, mod, tag, expression, mot. */
public final class ContractFilter {

    private final FilterConfig cfg;

    public ContractFilter(FilterConfig cfg) {
        this.cfg = cfg;
    }

    public Optional<Exclusion> checkItem(String id, ItemInfo info) {
        return check(id, cfg.blacklistItems(), info.tags(), info.name());
    }

    public Optional<Exclusion> checkEntity(String id, Set<String> tags) {
        return check(id, cfg.blacklistEntities(), tags, "");
    }

    public Optional<Exclusion> checkBiome(String id) {
        return check(id, cfg.blacklistBiomes(), Set.of(), "");
    }

    public Optional<Exclusion> checkStructure(String id) {
        return check(id, cfg.blacklistStructures(), Set.of(), "");
    }

    /** Un bloc refusé refuse aussi l'objet qui le pose. */
    public Optional<Exclusion> checkBlock(String id) {
        return check(id, cfg.blacklistBlocks(), Set.of(), "");
    }

    private Optional<Exclusion> check(String id, Set<String> ids, Set<String> tags, String name) {
        if (ids.contains(id)) {
            return of(id, ExclusionReason.BLACKLIST_ID, id);
        }
        int colon = id.indexOf(':');
        String ns = colon < 0 ? "minecraft" : id.substring(0, colon);
        if (cfg.blacklistMods().contains(ns)) {
            return of(id, ExclusionReason.BLACKLIST_MOD, ns);
        }
        for (String t : tags) {
            if (cfg.blacklistTags().contains(t)) {
                return of(id, ExclusionReason.BLACKLIST_TAG, t);
            }
        }
        for (Pattern p : cfg.blacklistRegex()) {
            if (p.matcher(id).find()) {
                return of(id, ExclusionReason.BLACKLIST_REGEX, p.pattern());
            }
        }
        String lowId = id.toLowerCase(Locale.ROOT);
        String lowName = name.toLowerCase(Locale.ROOT);
        for (String word : cfg.forbiddenWords()) {
            String w = word.toLowerCase(Locale.ROOT);
            if (!w.isEmpty() && (lowId.contains(w) || lowName.contains(w))) {
                return of(id, ExclusionReason.FORBIDDEN_WORD, word);
            }
        }
        return Optional.empty();
    }

    private static Optional<Exclusion> of(String id, ExclusionReason r, String detail) {
        return Optional.of(new Exclusion(id, r, detail));
    }
}
