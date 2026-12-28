package fr.eriniumgroup.skyzer.contracts;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.eriniumgroup.skyzer.contracts.gen.*;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Un petit contenu de jeu inventé, lu depuis {@code src/test/resources/contracts/fixture/}. */
public final class FixtureLoader {

    private FixtureLoader() {}

    public static JsonElement raw(String path) {
        try (InputStream in = FixtureLoader.class.getResourceAsStream("/contracts/fixture/" + path)) {
            if (in == null) {
                throw new IllegalStateException("fixture absente : " + path);
            }
            return JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public static FilterConfig filters() {
        return FilterConfig.parse(raw("filters.json"));
    }

    public static ContentSnapshot snapshot() {
        Map<String, ItemInfo> items = new LinkedHashMap<>();
        raw("items.json").getAsJsonObject().entrySet().forEach(e -> {
            JsonObject o = e.getValue().getAsJsonObject();
            items.put(e.getKey(), new ItemInfo(o.get("name").getAsString(), set(o.getAsJsonArray("tags")),
                    o.has("rarity") ? o.get("rarity").getAsString() : "common"));
        });
        Map<String, Set<String>> itemTags = sets(raw("item_tags.json").getAsJsonObject());
        Set<String> fluidTags = raw("fluid_tags.json").getAsJsonObject().keySet();
        List<RecipeEntry> recipes = new ArrayList<>();
        for (JsonElement e : raw("recipes.json").getAsJsonArray()) {
            JsonObject o = e.getAsJsonObject();
            String id = o.get("id").getAsString();
            String type = o.get("type").getAsString();
            if (o.has("raw")) {
                String path = id.substring(0, id.indexOf(':')) + "/" + id.substring(id.indexOf(':') + 1) + ".json";
                RawRecipeScanner.RawScan scan = RawRecipeScanner.scan(raw("raw_recipes/" + path).getAsJsonObject(),
                        itemTags::containsKey, fluidTags::contains);
                recipes.add(new RecipeEntry(id, type, scan.outputs(), scan.inputs()));
                continue;
            }
            List<InputSpec> inputs = new ArrayList<>();
            for (JsonElement in : o.getAsJsonArray("inputs")) {
                JsonObject i = in.getAsJsonObject();
                inputs.add(i.has("items") ? new InputSpec.Items(set(i.getAsJsonArray("items")))
                        : i.has("tag") ? new InputSpec.ItemTag(i.get("tag").getAsString())
                        : new InputSpec.FluidTag(i.get("fluid_tag").getAsString()));
            }
            recipes.add(new RecipeEntry(id, type, set(o.getAsJsonArray("outputs")), inputs));
        }
        List<LootSource> loot = new ArrayList<>();
        for (JsonElement e : raw("loot.json").getAsJsonArray()) {
            JsonObject o = e.getAsJsonObject();
            loot.add(new LootSource(o.get("table").getAsString(), LootKind.valueOf(o.get("kind").getAsString()),
                    o.get("owner").isJsonNull() ? null : o.get("owner").getAsString(), set(o.getAsJsonArray("items")),
                    set(o.getAsJsonArray("tags")), set(o.getAsJsonArray("tables"))));
        }
        JsonObject w = raw("world.json").getAsJsonObject();
        Map<String, WorldInfo.DimensionInfo> dimensions = new LinkedHashMap<>();
        w.getAsJsonObject("dimensions").entrySet().forEach(e -> {
            JsonObject d = e.getValue().getAsJsonObject();
            dimensions.put(e.getKey(), new WorldInfo.DimensionInfo(set(d.getAsJsonArray("biomes")),
                    sets(d.getAsJsonObject("structure_sets")), set(d.getAsJsonArray("natural_blocks"))));
        });
        Map<String, WorldInfo.EntityInfo> entities = new LinkedHashMap<>();
        w.getAsJsonObject("entities").entrySet().forEach(e -> {
            JsonObject o = e.getValue().getAsJsonObject();
            entities.put(e.getKey(), new WorldInfo.EntityInfo(o.get("category").getAsString(),
                    o.get("boss").getAsBoolean(), o.has("health") ? o.get("health").getAsDouble() : 20,
                    o.has("share") ? o.get("share").getAsDouble() : 1));
        });
        WorldInfo world = new WorldInfo(dimensions, sets(w.getAsJsonObject("biome_spawns")),
                sets(w.getAsJsonObject("structure_spawns")), entities, set(w.getAsJsonArray("registered_biomes")),
                set(w.getAsJsonArray("registered_structures")));
        // dans la fixture, chaque bloc porte l'objet de même identifiant
        Map<String, String> blockItem = new LinkedHashMap<>();
        items.keySet().forEach(i -> blockItem.put(i, i));
        return new ContentSnapshot(items, itemTags, fluidTags, recipes, loot, world, set(w.getAsJsonArray("trades")),
                blockItem);
    }

    private static Set<String> set(JsonArray a) {
        Set<String> out = new LinkedHashSet<>();
        a.forEach(e -> out.add(e.getAsString()));
        return out;
    }

    private static Map<String, Set<String>> sets(JsonObject o) {
        Map<String, Set<String>> out = new LinkedHashMap<>();
        o.entrySet().forEach(e -> out.put(e.getKey(), set(e.getValue().getAsJsonArray())));
        return out;
    }
}
