package fr.eriniumgroup.skyzer.contracts.gen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/** Lecture du JSON brut d'une recette dont les ingrédients sont cachés au code (Mekanism et autres). */
public final class RawRecipeScanner {

    private static final Set<String> OUTPUT_KEYS = Set.of("result", "results", "output", "outputs", "mainOutput",
            "secondaryOutput", "itemOutput");

    public record RawScan(Set<String> outputs, List<InputSpec> inputs, boolean broken) {}

    private static final class State {
        final Set<String> outputs = new LinkedHashSet<>();
        final List<InputSpec> inputs = new ArrayList<>();
        boolean broken;
    }

    private RawRecipeScanner() {}

    public static RawScan scan(JsonObject recipe, Predicate<String> isItemTag, Predicate<String> isFluidTag) {
        State s = new State();
        for (var e : recipe.entrySet()) {
            if (OUTPUT_KEYS.contains(e.getKey())) {
                outputs(e.getValue(), s, 0);
                if (e.getValue().isJsonPrimitive() && e.getValue().getAsJsonPrimitive().isString()) {
                    s.outputs.add(e.getValue().getAsString()); // forme « result » : "ns:id" (cuisson vanilla)
                }
            } else if (!e.getKey().equals("type") && !e.getKey().equals("conditions")) {
                inputs(e.getKey(), e.getValue(), s, isItemTag, isFluidTag, 0);
            }
        }
        return new RawScan(s.outputs, s.inputs, s.broken);
    }

    private static void outputs(JsonElement e, State s, int depth) {
        if (depth > 8) {
            return;
        }
        if (e.isJsonArray()) {
            e.getAsJsonArray().forEach(c -> outputs(c, s, depth + 1));
        } else if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("item") && o.get("item").isJsonPrimitive()) {
                s.outputs.add(o.get("item").getAsString());
            }
            o.entrySet().forEach(c -> {
                if (!c.getValue().isJsonPrimitive()) {
                    outputs(c.getValue(), s, depth + 1);
                }
            });
        }
    }

    private static void inputs(String path, JsonElement e, State s, Predicate<String> isItemTag,
                               Predicate<String> isFluidTag, int depth) {
        if (depth > 8) {
            return;
        }
        if (e.isJsonArray()) {
            e.getAsJsonArray().forEach(c -> inputs(path, c, s, isItemTag, isFluidTag, depth + 1));
            return;
        }
        if (!e.isJsonObject()) {
            return;
        }
        JsonObject o = e.getAsJsonObject();
        if (o.has("item") && o.get("item").isJsonPrimitive()) {
            s.inputs.add(new InputSpec.Items(Set.of(o.get("item").getAsString())));
            return;
        }
        if (o.has("tag") && o.get("tag").isJsonPrimitive()) {
            String tag = o.get("tag").getAsString();
            if (isItemTag.test(tag)) {
                s.inputs.add(new InputSpec.ItemTag(tag));
            } else if (isFluidTag.test(tag)) {
                s.inputs.add(new InputSpec.FluidTag(tag));
            } else if (path.toLowerCase(Locale.ROOT).contains("item")) {
                s.broken = true;
            } else {
                s.inputs.add(new InputSpec.NonItem(tag));
            }
            return;
        }
        if (o.has("fluid") && o.get("fluid").isJsonPrimitive()) {
            s.inputs.add(new InputSpec.NonItem(o.get("fluid").getAsString()));
            return;
        }
        o.entrySet().forEach(c -> inputs(path + "." + c.getKey(), c.getValue(), s, isItemTag, isFluidTag, depth + 1));
    }
}
