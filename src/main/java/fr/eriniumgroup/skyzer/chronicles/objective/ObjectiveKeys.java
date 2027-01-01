package fr.eriniumgroup.skyzer.chronicles.objective;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Clé stable de chaque objectif d'une quête, sous laquelle son compteur est rangé : son identifiant, ou à défaut son
 * type et sa cible (la quantité et le libellé peuvent changer sans perdre l'avancement). Réordonner ne déplace rien.
 */
public final class ObjectiveKeys {

    /** Un objectif qui ne nomme pas une cible unique (étiquette, zone, niveau…). */
    public static final Object ANY_TARGET = new Object();

    private ObjectiveKeys() {}

    /** Ce qu'un événement doit viser pour concerner cet objectif : un identifiant, ou {@link #ANY_TARGET}. */
    public static Object exactTarget(Objective o) {
        Optional<?> one = Optional.empty();
        if (o instanceof ItemObjective i) {
            one = i.item();
        } else if (o instanceof CraftObjective c) {
            one = c.item();
        } else if (o instanceof KillObjective k) {
            one = k.entity();
        } else if (o instanceof PlaceObjective b) {
            one = b.block();
        } else if (o instanceof BreakObjective b) {
            one = b.block();
        } else if (o instanceof VisitBiomeObjective b) {
            one = b.biome();
        } else if (o instanceof VisitDimensionObjective d) {
            one = Optional.of(d.dimension());
        } else if (o instanceof AdvancementObjective a) {
            one = Optional.of(a.advancement());
        } else if (o instanceof EventObjective e) {
            one = Optional.of(e.event());
        }
        return one.isPresent() ? one.get() : ANY_TARGET;
    }

    public static List<String> of(List<Objective> objectives) {
        Map<String, Integer> seen = new HashMap<>();
        List<String> out = new ArrayList<>(objectives.size());
        for (Objective o : objectives) {
            String key = o.id().orElseGet(() -> "@" + o.type().serializedName() + ":" + target(o));
            int n = seen.merge(key, 1, Integer::sum);
            out.add(n == 1 ? key : key + "~" + n);
        }
        return List.copyOf(out);
    }

    /** Un objectif d'état se constate (posséder, niveau, progrès, lieu, statistique) ; les autres comptent des gestes. */
    public static boolean isState(Objective o) {
        return o instanceof ItemObjective item && !item.consume() || o instanceof XpLevelObjective
                || o instanceof AdvancementObjective || o instanceof VisitBiomeObjective
                || o instanceof VisitDimensionObjective || o instanceof VisitStructureObjective || o instanceof ZoneObjective
                || o instanceof FluidObjective || o instanceof EnergyObjective || o instanceof StatObjective;
    }

    private static String either(Optional<?> one, Optional<?> tag) {
        return one.map(String::valueOf).orElseGet(() -> "#" + tag.map(String::valueOf).orElse(""));
    }

    private static String target(Objective o) {
        if (o instanceof ItemObjective i) {
            return either(i.item(), i.tag()) + i.nbt().map(String::valueOf).orElse("") + (i.consume() ? "!" : "");
        }
        if (o instanceof CraftObjective c) {
            return either(c.item(), c.tag());
        }
        if (o instanceof KillObjective k) {
            return either(k.entity(), k.entityTag());
        }
        if (o instanceof PlaceObjective b) {
            return either(b.block(), b.blockTag());
        }
        if (o instanceof BreakObjective b) {
            return either(b.block(), b.blockTag());
        }
        if (o instanceof VisitBiomeObjective b) {
            return either(b.biome(), b.biomeTag());
        }
        if (o instanceof VisitDimensionObjective d) {
            return d.dimension().toString();
        }
        if (o instanceof VisitStructureObjective s) {
            return either(s.structure(), s.structureTag());
        }
        if (o instanceof AdvancementObjective a) {
            return a.advancement().toString();
        }
        if (o instanceof EventObjective e) {
            return e.event().id();
        }
        if (o instanceof FluidObjective f) {
            return either(f.fluid(), f.fluidTag());
        }
        if (o instanceof ZoneObjective z) {
            return z.dimension() + "/" + z.x() + "/" + z.y() + "/" + z.z();
        }
        if (o instanceof StatObjective s) {
            return s.stat().toString();
        }
        return "";
    }
}
