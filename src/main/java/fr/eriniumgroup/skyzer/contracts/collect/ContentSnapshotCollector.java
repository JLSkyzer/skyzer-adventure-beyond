package fr.eriniumgroup.skyzer.contracts.collect;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.contracts.gen.*;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import fr.eriniumgroup.skyzer.contracts.gen.HarvestSources;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraftforge.common.Tags;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

/** Prend la photographie du contenu du jeu. Sur le thread serveur uniquement ; le calcul se fait ensuite ailleurs. */
public final class ContentSnapshotCollector {

    private ContentSnapshotCollector() {}

    public static ContentSnapshot collect(MinecraftServer server, Set<String> dimensions) {
        Map<String, ItemInfo> items = new LinkedHashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR) {
                continue;
            }
            String rarity;
            try {
                rarity = item.getRarity(new ItemStack(item)).name().toLowerCase(Locale.ROOT);
            } catch (RuntimeException | LinkageError e) {
                rarity = "rare";
            }
            if (!rarity.equals("common") && !rarity.equals("uncommon") && !rarity.equals("rare") && !rarity.equals("epic")) {
                rarity = "rare";
            }
            Set<String> tags = new LinkedHashSet<>();
            item.builtInRegistryHolder().tags().forEach(t -> tags.add(t.location().toString()));
            items.put(BuiltInRegistries.ITEM.getKey(item).toString(), new ItemInfo(item.getDescriptionId(), tags, rarity));
        }
        Map<String, Set<String>> itemTags = tags(BuiltInRegistries.ITEM);
        Map<String, Set<String>> blockTags = tags(BuiltInRegistries.BLOCK);
        Set<String> crops = new LinkedHashSet<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (block instanceof CropBlock || block instanceof NetherWartBlock) {
                crops.add(BuiltInRegistries.BLOCK.getKey(block).toString());
            }
        }
        blockTags.put(HarvestSources.CROPS, crops);
        Set<String> fluidTags = new LinkedHashSet<>();
        BuiltInRegistries.FLUID.getTagNames().forEach(t -> fluidTags.add(t.location().toString()));
        Map<String, String> blockItem = new LinkedHashMap<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            Item item = block.asItem();
            if (item != Items.AIR) {
                blockItem.put(BuiltInRegistries.BLOCK.getKey(block).toString(),
                        BuiltInRegistries.ITEM.getKey(item).toString());
            }
        }
        return new ContentSnapshot(items, itemTags, fluidTags, recipes(server, itemTags.keySet(), fluidTags),
                loot(server), world(server, dimensions), TradeScanner.scan(server.overworld()), blockItem, blockTags);
    }

    private static <T> Map<String, Set<String>> tags(Registry<T> registry) {
        Map<String, Set<String>> out = new LinkedHashMap<>();
        registry.getTags().forEach(pair -> {
            Set<String> ids = new LinkedHashSet<>();
            pair.getSecond().forEach(h -> h.unwrapKey().ifPresent(k -> ids.add(k.location().toString())));
            out.put(pair.getFirst().location().toString(), ids);
        });
        return out;
    }

    private static List<RecipeEntry> recipes(MinecraftServer server, Set<String> itemTags, Set<String> fluidTags) {
        List<RecipeEntry> out = new ArrayList<>();
        int failures = 0;
        for (Recipe<?> recipe : server.getRecipeManager().getRecipes()) {
            try {
                RecipeEntry e = recipe(server, recipe, itemTags, fluidTags);
                if (e != null) {
                    out.add(e);
                }
            } catch (RuntimeException | LinkageError e) {
                failures++;
            }
        }
        if (failures > 0) {
            SkyzerBeyond.LOGGER.warn("[Contracts] {} unreadable recipe(s), ignored", failures);
        }
        return out;
    }

    private static RecipeEntry recipe(MinecraftServer server, Recipe<?> recipe, Set<String> itemTags,
                                      Set<String> fluidTags) {
        ResourceLocation id = recipe.getId();
        ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
        Set<String> outputs = new LinkedHashSet<>();
        ItemStack result = recipe.getResultItem(server.registryAccess());
        if (!result.isEmpty()) {
            outputs.add(BuiltInRegistries.ITEM.getKey(result.getItem()).toString());
        }
        List<InputSpec> inputs = new ArrayList<>();
        for (Ingredient ingredient : recipe.getIngredients()) {
            if (ingredient.isEmpty()) {
                continue;
            }
            Set<String> ids = new LinkedHashSet<>();
            for (ItemStack s : ingredient.getItems()) {
                // un tag vide s'affiche comme une barrière : l'ingrédient est alors impossible
                if (!s.isEmpty() && !s.is(Items.BARRIER)) {
                    ids.add(BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
                }
            }
            inputs.add(new InputSpec.Items(ids));
        }
        boolean foreign = type != null && !type.getNamespace().equals("minecraft");
        boolean hidden = inputs.isEmpty() && !recipe.isSpecial();
        if (hidden || foreign) {
            JsonObject raw = raw(server, id);
            if (raw != null) {
                RawRecipeScanner.RawScan scan = RawRecipeScanner.scan(raw, itemTags::contains, fluidTags::contains);
                for (String o : scan.outputs()) {
                    ResourceLocation rl = ResourceLocation.tryParse(o);
                    if (rl != null && BuiltInRegistries.ITEM.containsKey(rl)) {
                        outputs.add(rl.toString());
                    }
                }
                if (hidden) {
                    inputs.addAll(scan.inputs());
                    if (scan.broken()) {
                        inputs.add(new InputSpec.Items(Set.of()));
                    }
                }
            }
        }
        // sans aucune entrée connue, rien ne prouve que le résultat s'obtienne : la recette est ignorée
        if (outputs.isEmpty() || inputs.isEmpty()) {
            return null;
        }
        return new RecipeEntry(id.toString(), String.valueOf(type), outputs, inputs);
    }

    private static JsonObject raw(MinecraftServer server, ResourceLocation id) {
        ResourceLocation file = new ResourceLocation(id.getNamespace(), "recipes/" + id.getPath() + ".json");
        Optional<Resource> resource = server.getResourceManager().getResource(file);
        if (resource.isEmpty()) {
            return null;
        }
        try (BufferedReader reader = resource.get().openAsReader()) {
            JsonElement json = JsonParser.parseReader(reader);
            return json.isJsonObject() ? json.getAsJsonObject() : null;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static List<LootSource> loot(MinecraftServer server) {
        Map<ResourceLocation, String> blocks = new HashMap<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            blocks.put(block.getLootTable(), BuiltInRegistries.BLOCK.getKey(block).toString());
        }
        Map<ResourceLocation, String> entities = new HashMap<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            entities.put(type.getDefaultLootTable(), BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
        }
        List<LootSource> out = new ArrayList<>();
        int failures = 0;
        var files = server.getResourceManager().listResources("loot_tables", rl -> rl.getPath().endsWith(".json"));
        for (var entry : files.entrySet()) {
            String path = entry.getKey().getPath();
            ResourceLocation table = new ResourceLocation(entry.getKey().getNamespace(),
                    path.substring("loot_tables/".length(), path.length() - ".json".length()));
            Set<String> items = new LinkedHashSet<>();
            Set<String> tags = new LinkedHashSet<>();
            Set<String> tables = new LinkedHashSet<>();
            try (BufferedReader reader = entry.getValue().openAsReader()) {
                walk(JsonParser.parseReader(reader), items, tags, tables, 0);
            } catch (IOException | RuntimeException e) {
                failures++;
                continue;
            }
            LootKind kind;
            String owner = null;
            String p = table.getPath();
            if (blocks.containsKey(table)) {
                kind = LootKind.BLOCK;
                owner = blocks.get(table);
            } else if (entities.containsKey(table)) {
                kind = LootKind.ENTITY;
                owner = entities.get(table);
            } else if (p.startsWith("chests/")) {
                kind = LootKind.CHEST;
            } else if (p.startsWith("gameplay/fishing")) {
                kind = LootKind.FISHING;
            } else if (p.startsWith("gameplay/")) {
                kind = LootKind.GAMEPLAY;
            } else if (p.startsWith("archaeology/")) {
                kind = LootKind.ARCHAEOLOGY;
            } else if (p.startsWith("blocks/")) {
                kind = LootKind.BLOCK;
            } else if (p.startsWith("entities/")) {
                kind = LootKind.ENTITY;
            } else {
                kind = LootKind.OTHER;
            }
            out.add(new LootSource(table.toString(), kind, owner, items, tags, tables));
        }
        if (failures > 0) {
            SkyzerBeyond.LOGGER.warn("[Contracts] {} unreadable loot table(s), ignored", failures);
        }
        return out;
    }

    private static void walk(JsonElement e, Set<String> items, Set<String> tags, Set<String> tables, int depth) {
        if (depth > 32) {
            return;
        }
        if (e.isJsonArray()) {
            e.getAsJsonArray().forEach(c -> walk(c, items, tags, tables, depth + 1));
            return;
        }
        if (!e.isJsonObject()) {
            return;
        }
        JsonObject o = e.getAsJsonObject();
        if (o.has("type") && o.get("type").isJsonPrimitive() && o.has("name") && o.get("name").isJsonPrimitive()) {
            String type = o.get("type").getAsString().replace("minecraft:", "");
            ResourceLocation name = ResourceLocation.tryParse(o.get("name").getAsString());
            if (name != null) {
                switch (type) {
                    case "item" -> items.add(name.toString());
                    case "tag" -> tags.add(name.toString());
                    case "loot_table" -> tables.add(name.toString());
                    default -> {
                    }
                }
            }
        }
        o.entrySet().forEach(c -> walk(c.getValue(), items, tags, tables, depth + 1));
    }

    private static WorldInfo world(MinecraftServer server, Set<String> wanted) {
        Registry<Biome> biomes = server.registryAccess().registryOrThrow(Registries.BIOME);
        Registry<Structure> structures = server.registryAccess().registryOrThrow(Registries.STRUCTURE);

        Map<String, WorldInfo.DimensionInfo> dimensions = new LinkedHashMap<>();
        WorldgenBlockScanner scanner = new WorldgenBlockScanner(server.overworld());
        for (ServerLevel level : server.getAllLevels()) {
            Set<String> dimBiomes = new LinkedHashSet<>();
            Set<Holder<Biome>> possible = level.getChunkSource().getGenerator().getBiomeSource().possibleBiomes();
            possible.forEach(h -> id(h).ifPresent(dimBiomes::add));
            Map<String, Set<String>> sets = new LinkedHashMap<>();
            for (Holder<StructureSet> set : level.getChunkSource().getGeneratorState().possibleStructureSets()) {
                Set<String> in = new LinkedHashSet<>();
                // un ensemble peut mêler des structures dont aucun biome n'existe ici : elles n'y naîtront jamais
                set.value().structures().stream()
                        .filter(entry -> entry.structure().value().biomes().stream().anyMatch(possible::contains))
                        .forEach(entry -> id(entry.structure()).ifPresent(in::add));
                id(set).ifPresent(setId -> sets.put(setId, in));
            }
            dimensions.put(level.dimension().location().toString(),
                    new WorldInfo.DimensionInfo(dimBiomes, sets, scanner.scan(level)));
        }
        if (scanner.failures() > 0) {
            SkyzerBeyond.LOGGER.warn("[Contracts] {} unreadable worldgen element(s)", scanner.failures());
        }

        Map<String, Set<String>> biomeSpawns = new LinkedHashMap<>();
        Map<String, Double> shares = new LinkedHashMap<>();
        Set<String> registeredBiomes = new LinkedHashSet<>();
        biomes.holders().forEach(h -> {
            String id = h.key().location().toString();
            registeredBiomes.add(id);
            Set<String> mobs = new LinkedHashSet<>();
            for (MobCategory category : MobCategory.values()) {
                var spawns = h.value().getMobSettings().getMobs(category).unwrap();
                double total = spawns.stream().mapToInt(s -> s.getWeight().asInt()).sum();
                for (MobSpawnSettings.SpawnerData s : spawns) {
                    String mob = BuiltInRegistries.ENTITY_TYPE.getKey(s.type).toString();
                    mobs.add(mob);
                    shares.merge(mob, total <= 0 ? 0 : s.getWeight().asInt() / total, Math::max);
                }
            }
            biomeSpawns.put(id, mobs);
        });
        Map<String, Set<String>> structureSpawns = new LinkedHashMap<>();
        Set<String> registeredStructures = new LinkedHashSet<>();
        structures.holders().forEach(h -> {
            String id = h.key().location().toString();
            registeredStructures.add(id);
            Set<String> mobs = new LinkedHashSet<>();
            h.value().spawnOverrides().values().forEach(override -> override.spawns().unwrap()
                    .forEach(s -> mobs.add(BuiltInRegistries.ENTITY_TYPE.getKey(s.type).toString())));
            structureSpawns.put(id, mobs);
        });

        Map<String, WorldInfo.EntityInfo> entities = new LinkedHashMap<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
            entities.put(id, new WorldInfo.EntityInfo(type.getCategory().name(), type.is(Tags.EntityTypes.BOSSES),
                    health(type), shares.getOrDefault(id, 1.0), type.builtInRegistryHolder().tags()
                    .map(t -> t.location().toString()).collect(Collectors.toUnmodifiableSet())));
        }
        return new WorldInfo(dimensions, biomeSpawns, structureSpawns, entities, registeredBiomes, registeredStructures,
                BiomeShares.measure(server, wanted));
    }

    @SuppressWarnings("unchecked")
    private static double health(EntityType<?> type) {
        if (!DefaultAttributes.hasSupplier(type)) {
            return 0;
        }
        var stats = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type);
        return stats.hasAttribute(Attributes.MAX_HEALTH) ? stats.getBaseValue(Attributes.MAX_HEALTH) : 0;
    }

    private static Optional<String> id(Holder<?> holder) {
        return holder.unwrapKey().map(k -> k.location().toString());
    }
}
