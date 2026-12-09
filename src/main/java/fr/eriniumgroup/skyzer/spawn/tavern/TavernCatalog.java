package fr.eriniumgroup.skyzer.spawn.tavern;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.config.DataDir;
import fr.eriniumgroup.skyzer.core.persistence.JsonFiles;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.alchemy.Potion;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Catalogue de la taverne : {@code config/skyzer_beyond/taverne.json}. Une entrée hors règle est ignorée (journal), le fichier reste intact. */
public final class TavernCatalog {

    public static final int MAX_ENTRIES = 40, DEFAULT_MAX_TICKS = 1_200;
    private static volatile Map<ResourceLocation, List<int[]>> vanillaCache;
    private static List<TavernEntry> cached = List.of();

    private TavernCatalog() {}

    private static Path file() {
        return DataDir.root().resolve("taverne.json");
    }

    /** Pour chaque effet, les couples {@code [amplificateur, durée]} des potions vanilla qui le donnent. */
    public static Map<ResourceLocation, List<int[]>> vanillaPotions() {
        Map<ResourceLocation, List<int[]>> m = vanillaCache;
        if (m == null) {
            m = new HashMap<>();
            for (Potion potion : BuiltInRegistries.POTION) {
                for (MobEffectInstance e : potion.getEffects()) {
                    ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(e.getEffect());
                    if (id != null) {
                        m.computeIfAbsent(id, k -> new ArrayList<>()).add(new int[]{e.getAmplifier(), e.getDuration()});
                    }
                }
            }
            vanillaCache = m;
        }
        return m;
    }

    /** Entrées valides du fichier (relu à chaque appel, la dernière lecture valide est gardée si le fichier devient invalide). */
    public static synchronized List<TavernEntry> entries(int maxEffectTicks) {
        Optional<List<TavernEntry>> read = JsonFiles.read(file(), TavernEntry.LIST_CODEC);
        if (read.isPresent()) {
            cached = validate(read.get(), vanillaPotions(), maxEffectTicks);
        }
        return cached;
    }

    /** Filtre pur : identifiants valides et uniques, au plus 40 entrées, effets dans les bornes. */
    public static List<TavernEntry> validate(List<TavernEntry> raw, Map<ResourceLocation, List<int[]>> potions, int maxTicks) {
        List<TavernEntry> out = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (TavernEntry e : raw) {
            if (out.size() >= MAX_ENTRIES || !TavernEntry.ID.matcher(e.id()).matches() || !seen.add(e.id()) || e.priceCents() < 0
                    || !(e.kind().equals("drink") || e.kind().equals("meal"))) {
                SkyzerBeyond.LOGGER.warn("[skyzer_beyond] taverne : entrée ignorée ({})", e.id());
                continue;
            }
            boolean ok = true;
            for (TavernEntry.EffectSpec spec : e.effects()) {
                Optional<String> v = TavernEffectRules.violation(spec.rule(), potions, maxTicks);
                if (v.isPresent()) {
                    SkyzerBeyond.LOGGER.warn("[skyzer_beyond] taverne : {} non vendu, effet refusé : {}", e.id(), v.get());
                    ok = false;
                    break;
                }
            }
            if (ok) {
                out.add(e);
            }
        }
        return List.copyOf(out);
    }

    public static synchronized boolean save(List<TavernEntry> list) {
        try {
            JsonFiles.write(file(), TavernEntry.LIST_CODEC, list);
            return true;
        } catch (IOException e) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] écriture du catalogue de la taverne impossible", e);
            return false;
        }
    }
}
