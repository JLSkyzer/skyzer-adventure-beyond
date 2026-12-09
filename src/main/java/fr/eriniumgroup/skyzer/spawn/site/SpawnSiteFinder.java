package fr.eriniumgroup.skyzer.spawn.site;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Recherche pure du site du spawn : premier candidat (par distance au centre) plat, sec et sans structure majeure. */
public final class SpawnSiteFinder {

    private SpawnSiteFinder() {}

    /** Quantile par rang sur un tableau trié : {@code trié[floor(p × (n − 1))]}. */
    public static int quantile(int[] sorted, double p) {
        return sorted[(int) Math.floor(p * (sorted.length - 1))];
    }

    public static int median(int[] sorted) {
        return sorted[(sorted.length - 1) / 2];
    }

    private record Candidate(int x, int z, double dist, double angle) {}

    private record Eval(int baseY, int relief, boolean water, boolean structure) {
        long score() {
            return (water ? 1_000_000L : 0) + (structure ? 10_000L : 0) + relief;
        }

        boolean ok(int maxRelief) {
            return !water && !structure && relief <= maxRelief;
        }
    }

    /**
     * @param footprint masque {@code [x][z]} de l'emprise (indices du fichier, centre au milieu), au pas de 1 bloc ; null = carré plein
     */
    public static SiteResult find(SiteParams p, HeightSampler h, BiomeSampler b, StructureProbe s, boolean[][] footprint) {
        List<Candidate> candidates = new ArrayList<>();
        int n = p.radius() / p.step();
        for (int i = -n; i <= n; i++) {
            for (int j = -n; j <= n; j++) {
                int dx = i * p.step(), dz = j * p.step();
                double d = Math.hypot(dx, dz);
                if (d <= p.radius()) {
                    double a = Math.atan2(dz, dx);
                    candidates.add(new Candidate(p.centerX() + dx, p.centerZ() + dz, d, a < 0 ? a + 2 * Math.PI : a));
                }
            }
        }
        candidates.sort((c1, c2) -> c1.dist() != c2.dist() ? Double.compare(c1.dist(), c2.dist()) : Double.compare(c1.angle(), c2.angle()));

        Map<Long, Integer> heights = new HashMap<>();
        Map<Long, Boolean> waters = new HashMap<>();
        Map<Long, Boolean> chunkStructure = new HashMap<>();
        StructureProbe cached = (cx, cz) -> chunkStructure.computeIfAbsent(key(cx, cz), k -> s.hasMajorStart(cx, cz));
        Candidate best = null;
        Eval bestEval = null;
        int fine = 0;
        for (Candidate c : candidates) {
            // étage 1 : grille grossière (pas des candidats), points partagés entre voisins : très peu d'appels au générateur
            Eval e = evaluate(p, c, h, b, cached, footprint, heights, waters, p.step(), false);
            if (!e.water() && e.relief() <= p.maxRelief() + COARSE_SLACK) {
                // structure d'abord : un sondage par chunk, mis en cache, bien moins cher qu'une évaluation fine
                if (hasStructure(p, c, cached)) {
                    e = new Eval(e.baseY(), e.relief(), false, true);
                } else if (fine < MAX_FINE) {
                    // étage 2 : évaluation fine, seulement pour les candidats qui ont passé l'étage 1
                    fine++;
                    e = evaluate(p, c, h, b, cached, footprint, heights, waters, p.sampleStep(), true);
                    if (e.ok(p.maxRelief())) {
                        return new SiteResult(c.x(), c.z(), e.baseY(), e.relief(), true, false, "ok");
                    }
                }
            }
            if (bestEval == null || e.score() < bestEval.score()) {
                best = c;
                bestEval = e;
            }
        }
        if (best == null) {
            return new SiteResult(p.centerX(), p.centerZ(), p.seaLevel(), 0, false, false, "aucun candidat");
        }
        String reason = bestEval.water() ? "eau" : bestEval.structure() ? "structure" : "relief " + bestEval.relief();
        return new SiteResult(best.x(), best.z(), bestEval.baseY(), bestEval.relief(), false, bestEval.water(), reason);
    }

    /** Tolérance de relief de l'étage grossier (il sous-échantillonne : il ne doit jamais écarter un site que l'étage fin accepterait). */
    private static final int COARSE_SLACK = 6;

    /** Évaluations fines au plus par recherche : chacune coûte des centaines d'appels au générateur (mesuré ≈ 1,5 ms l'appel). */
    private static final int MAX_FINE = 150;

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }

    private static Eval evaluate(SiteParams p, Candidate c, HeightSampler h, BiomeSampler b, StructureProbe s, boolean[][] footprint,
                                 Map<Long, Integer> heights, Map<Long, Boolean> waters, int step, boolean withStructure) {
        int half = p.footprintHalf(), reach = half + p.ringWidth();
        int start = reach - reach % step; // grille alignée sur le multiple de pas : les points grossiers sont aussi des points fins
        boolean water = false;
        List<Integer> inside = new ArrayList<>();
        for (int dz = -start; dz <= start; dz += step) {
            for (int dx = -start; dx <= start; dx += step) {
                boolean inFootprint = Math.abs(dx) <= half && Math.abs(dz) <= half
                        && (footprint == null || footprint[dx + half][dz + half]);
                boolean inRing = !inFootprint && Math.abs(dx) <= reach && Math.abs(dz) <= reach;
                if (!inFootprint && !inRing) {
                    continue;
                }
                int x = c.x() + dx, z = c.z() + dz;
                long k = key(x, z);
                int g = heights.computeIfAbsent(k, kk -> h.groundY(x, z));
                boolean w = waters.computeIfAbsent(k, kk -> b.isWater(x, z));
                if (w || g < p.seaLevel()) {
                    water = true;
                }
                if (inFootprint) {
                    inside.add(g);
                }
            }
        }
        int[] sorted = inside.stream().mapToInt(Integer::intValue).sorted().toArray();
        if (sorted.length == 0) {
            return new Eval(p.seaLevel(), 0, water, false);
        }
        int relief = quantile(sorted, 0.9) - quantile(sorted, 0.1);
        int base = median(sorted);
        return new Eval(base, relief, water, withStructure && hasStructure(p, c, s));
    }

    private static boolean hasStructure(SiteParams p, Candidate c, StructureProbe s) {
        int half = p.footprintHalf();
        boolean structure = false;
        int margin = half + p.zoneMargin();
        int minCx = Math.floorDiv(c.x() - margin, 16), maxCx = Math.floorDiv(c.x() + margin, 16);
        int minCz = Math.floorDiv(c.z() - margin, 16), maxCz = Math.floorDiv(c.z() + margin, 16);
        for (int cx = minCx; cx <= maxCx && !structure; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                if (s.hasMajorStart(cx, cz)) {
                    structure = true;
                    break;
                }
            }
        }
        return structure;
    }
}
