package fr.eriniumgroup.skyzer.contracts.gen;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import fr.eriniumgroup.skyzer.contracts.model.HarvestWay;

/**
 * Objets qu'un Contrat de récolte peut viser. La progression n'est comptée qu'à la création de l'objet (butin d'un
 * mob tué, pêche, atelier, four) : un objet sans l'une de ces sources, ou qu'on peut refabriquer en boucle (lingot et
 * bloc, pépites), reste en livraison. Exception : les récoltes d'une culture arrivée à maturité sont comptées à la
 * casse (le décompactage à l'atelier, lui, ne compte jamais).
 */
public final class HarvestSources {

    /** Tag dérivé, posé par la collecte : les blocs dont la casse à maturité est comptée. */
    public static final String CROPS = "skyzer_beyond:crops";

    /** Les recettes dont le résultat déclenche un événement compté. */
    private static final Set<String> COUNTED = Set.of("minecraft:crafting", "minecraft:smelting", "minecraft:blasting",
            "minecraft:smoking");

    private HarvestSources() {}

    static Map<String, Set<HarvestWay>> solve(ContentSnapshot s, Set<String> obtainable, Set<String> findableMobs) {
        Map<String, LootSource> tables = new HashMap<>();
        s.loot().forEach(l -> tables.put(l.table(), l));
        Map<String, Set<HarvestWay>> out = new HashMap<>();
        for (LootSource l : s.loot()) {
            if (l.kind() == LootKind.FISHING
                    || l.kind() == LootKind.ENTITY && l.owner() != null && findableMobs.contains(l.owner())) {
                add(out, ObtainabilitySolver.drops(s, tables, l),
                        l.kind() == LootKind.FISHING ? HarvestWay.FISHING : HarvestWay.MOB);
            }
        }

        Map<String, Set<String>> graph = new HashMap<>();
        for (RecipeEntry r : s.recipes()) {
            for (String in : inputs(s, r)) {
                graph.computeIfAbsent(in, k -> new LinkedHashSet<>()).addAll(r.outputs());
            }
        }
        Map<String, Integer> component = components(graph);
        Set<String> looping = new HashSet<>();
        for (RecipeEntry r : s.recipes()) {
            if (!COUNTED.contains(r.type())) {
                continue;
            }
            Set<String> inputs = inputs(s, r);
            boolean possible = r.inputs().stream().allMatch(in -> in instanceof InputSpec.FluidTag
                    || alternatives(s, in).stream().anyMatch(obtainable::contains));
            for (String result : r.outputs()) {
                Integer own = component.get(result);
                if (own != null && inputs.stream().anyMatch(in -> own.equals(component.get(in)))) {
                    looping.add(result);
                } else if (possible) {
                    add(out, Set.of(result), r.type().equals("minecraft:crafting") ? HarvestWay.CRAFT : HarvestWay.COOK);
                }
            }
        }
        out.keySet().removeAll(looping);
        Set<String> crops = s.blockTags().getOrDefault(CROPS, Set.of());
        for (LootSource l : s.loot()) {
            if (l.kind() == LootKind.BLOCK && l.owner() != null && crops.contains(l.owner())) {
                add(out, ObtainabilitySolver.drops(s, tables, l), HarvestWay.CROP);
            }
        }
        return out;
    }

    private static void add(Map<String, Set<HarvestWay>> out, Set<String> items, HarvestWay way) {
        items.forEach(i -> out.computeIfAbsent(i, k -> EnumSet.noneOf(HarvestWay.class)).add(way));
    }

    private static Set<String> alternatives(ContentSnapshot s, InputSpec in) {
        if (in instanceof InputSpec.Items i) {
            return i.ids();
        }
        return in instanceof InputSpec.ItemTag t ? s.itemTags().getOrDefault(t.tag(), Set.of()) : Set.of();
    }

    private static Set<String> inputs(ContentSnapshot s, RecipeEntry r) {
        Set<String> out = new LinkedHashSet<>();
        r.inputs().forEach(in -> out.addAll(alternatives(s, in)));
        return out;
    }

    /** Composantes fortement connexes (Tarjan, sans récursion : les chaînes d'un pack sont longues). */
    private static Map<String, Integer> components(Map<String, Set<String>> graph) {
        Map<String, Integer> index = new HashMap<>();
        Map<String, Integer> low = new HashMap<>();
        Map<String, Integer> component = new HashMap<>();
        Deque<String> stack = new ArrayDeque<>();
        Deque<String> path = new ArrayDeque<>();
        Deque<Iterator<String>> next = new ArrayDeque<>();
        for (String root : graph.keySet()) {
            if (index.containsKey(root)) {
                continue;
            }
            String visit = root;
            while (visit != null || !path.isEmpty()) {
                if (visit != null) {
                    int i = index.size();
                    index.put(visit, i);
                    low.put(visit, i);
                    stack.push(visit);
                    path.push(visit);
                    next.push(graph.getOrDefault(visit, Set.of()).iterator());
                    visit = null;
                }
                String node = path.peek();
                Iterator<String> it = next.peek();
                while (visit == null && it.hasNext()) {
                    String to = it.next();
                    if (!index.containsKey(to)) {
                        visit = to;
                    } else if (!component.containsKey(to)) {
                        low.merge(node, index.get(to), Math::min);
                    }
                }
                if (visit != null) {
                    continue;
                }
                path.pop();
                next.pop();
                if (!path.isEmpty()) {
                    low.merge(path.peek(), low.get(node), Math::min);
                }
                if (low.get(node).equals(index.get(node))) {
                    int id = index.get(node);
                    String member;
                    do {
                        member = stack.pop();
                        component.put(member, id);
                    } while (!member.equals(node));
                }
            }
        }
        return component;
    }
}
