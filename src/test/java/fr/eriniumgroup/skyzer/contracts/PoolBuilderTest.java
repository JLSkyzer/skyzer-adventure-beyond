package fr.eriniumgroup.skyzer.contracts;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.contracts.draw.ContractDrawer;
import fr.eriniumgroup.skyzer.contracts.draw.DifficultyScale;
import fr.eriniumgroup.skyzer.contracts.draw.DrawRequest;
import fr.eriniumgroup.skyzer.contracts.gen.*;
import fr.eriniumgroup.skyzer.contracts.model.*;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class PoolBuilderTest {

    private static final DifficultyConfig DIFF = difficulty("{\"rarity_depth_bonus\":{\"uncommon\":1,\"rare\":2,\"epic\":4},"
            + "\"item_overrides\":{\"minecraft:diamond\":4}}");

    private final ContractPools pools = PoolBuilder.build(FixtureLoader.snapshot(), FixtureLoader.filters(), DIFF);

    private static DifficultyConfig difficulty(String json) {
        return DifficultyConfig.parse(com.google.gson.JsonParser.parseString(json));
    }

    private PoolTarget item(String id) {
        return pools.items().stream().filter(t -> t.id().equals(id)).findFirst()
                .orElseThrow(() -> new AssertionError(id));
    }

    @Test
    void rareteEtButinRendentDifficile() {
        assertEquals(Difficulty.HARD, item("minecraft:heart_of_the_sea").difficulty());
        assertEquals(2, DifficultyScale.quantity(DIFF, item("minecraft:heart_of_the_sea"), ContractType.DELIVERY,
                ContractPeriod.DAILY));
        assertEquals(4, item("skyzer_test:rare_gem").depth());
        assertEquals(Difficulty.EASY, item("minecraft:iron_ingot").difficulty());
    }

    @Test
    void quantites() {
        PoolTarget ingot = item("minecraft:iron_ingot");
        assertEquals(16, DifficultyScale.quantity(DIFF, ingot, ContractType.HARVEST, ContractPeriod.DAILY));
        assertEquals(64, DifficultyScale.quantity(DIFF, ingot, ContractType.HARVEST, ContractPeriod.WEEKLY));
        PoolTarget diamond = new PoolTarget(TargetKind.ITEM, "minecraft:diamond", 1, Difficulty.HARD, 5, false, "minecraft");
        assertEquals(4, DifficultyScale.quantity(DIFF, diamond, ContractType.DELIVERY, ContractPeriod.DAILY));
        assertEquals(1, DifficultyScale.quantity(DIFF, pools.bosses().get(0), ContractType.HUNT, ContractPeriod.WEEKLY));
    }

    /** Un monstre de 10 000 points de vie ne se demande jamais par dix, et surtout pas en « Facile ». */
    @Test
    void chasseSelonLaForceEtLaRarete() {
        assertEquals(Difficulty.EASY, DifficultyScale.ofMonster(DIFF, 20, 0.2));
        assertEquals(Difficulty.MEDIUM, DifficultyScale.ofMonster(DIFF, 60, 0.2));
        assertEquals(Difficulty.HARD, DifficultyScale.ofMonster(DIFF, 150, 0.2));
        assertEquals(Difficulty.MEDIUM, DifficultyScale.ofMonster(DIFF, 20, 0.001));
        long[] daily = new long[3];
        for (Difficulty d : Difficulty.values()) {
            daily[d.ordinal()] = DifficultyScale.quantity(DIFF, new PoolTarget(TargetKind.ENTITY, "a:b", 1, d, 0, false, "a"),
                    ContractType.HUNT, ContractPeriod.DAILY);
        }
        org.junit.jupiter.api.Assertions.assertArrayEquals(new long[]{10, 5, 2}, daily);
        ContentSnapshot s = FixtureLoader.snapshot();
        WorldInfo w = s.world();
        java.util.Map<String, WorldInfo.EntityInfo> entities = new java.util.LinkedHashMap<>(w.entities());
        entities.put("minecraft:zombie", new WorldInfo.EntityInfo("MONSTER", false, 10_000, 0.2));
        ContractPools built = PoolBuilder.build(new ContentSnapshot(s.items(), s.itemTags(), s.fluidTags(), s.recipes(),
                s.loot(), new WorldInfo(w.dimensions(), w.biomeSpawns(), w.structureSpawns(), entities, w.registeredBiomes(),
                w.registeredStructures()), s.tradeResults(), s.blockItem(), s.blockTags()), FixtureLoader.filters(), DIFF);
        assertTrue(built.entities().stream().noneMatch(t -> t.id().equals("minecraft:zombie")));
        assertTrue(built.report().lines().stream().anyMatch(l -> l.startsWith("minecraft:zombie TOO_STRONG")));
        assertTrue(pools.entities().stream().anyMatch(t -> t.id().equals("minecraft:zombie")));
    }

    @Test
    void bonusDeRarete() {
        DifficultyConfig c = difficulty("{\"rarity_depth_bonus\":{\"rare\":1}}");
        assertEquals(3, DifficultyScale.effectiveDepth(c, 2, "rare", false));
        assertEquals(2, DifficultyScale.effectiveDepth(c, 2, "inconnue", false));
    }

    @Test
    void rapportEtExclusions() {
        assertTrue(pools.report().lines().stream().anyMatch(l -> l.startsWith("minecraft:command_block FORBIDDEN_WORD")));
        assertTrue(pools.items().stream().noneMatch(t -> t.id().contains("creative") || t.id().contains("orphan")
                || t.id().equals("minecraft:knowledge_book")));
    }

    @Test
    void actes() {
        assertEquals(2, item("create:andesite_alloy").act());
        assertEquals(1, item("minecraft:iron_ingot").act());
        assertEquals(2, pools.dimensions().stream().filter(t -> t.id().equals("minecraft:the_nether")).findFirst()
                .orElseThrow().act());
    }

    private static final Map<ContractType, Integer> ALL = Map.of(ContractType.HARVEST, 1, ContractType.DELIVERY, 1,
            ContractType.HUNT, 1, ContractType.EXPLORE, 1);

    private Optional<ContractDraft> draw(ContractPools from, ContractPeriod period, int act, Set<String> exclude,
                                         double boss, long seed) {
        return ContractDrawer.draw(from, DIFF, new DrawRequest(SkyzerOrder.ENGRENAGE, period, act, exclude, boss, ALL),
                new Random(seed));
    }

    @Test
    void respecteActeEtJamaisDeBossEnQuotidien() {
        for (long seed = 0; seed < 300; seed++) {
            ContractDraft d = draw(pools, ContractPeriod.DAILY, 1, Set.of(), 1.0, seed).orElseThrow();
            assertTrue(d.act() <= 1, d.target());
            assertFalse(d.boss());
        }
    }

    @Test
    void bossPossibleEnHebdo() {
        boolean seen = false;
        for (long seed = 0; seed < 300 && !seen; seed++) {
            seen = draw(pools, ContractPeriod.WEEKLY, 3, Set.of(), 1.0, seed).orElseThrow().boss();
        }
        assertTrue(seen);
    }

    @Test
    void exclutCiblesDejaTirees() {
        Set<String> exclude = new HashSet<>();
        Optional<ContractDraft> d;
        int n = 0;
        while ((d = draw(pools, ContractPeriod.DAILY, 3, exclude, 0, n)).isPresent() && n++ < 500) {
            assertTrue(exclude.add(d.get().target()), d.get().target());
        }
        assertFalse(exclude.isEmpty());
    }

    @Test
    void recolteSeulementPourLesSourcesComptees() {
        for (String id : List.of("minecraft:rotten_flesh", "minecraft:blaze_rod", "minecraft:iron_ingot")) {
            assertTrue(item(id).harvestable(), id);
        }
        // bloc cassé, coffre, machine : jamais comptés
        for (String id : List.of("minecraft:oak_log", "minecraft:raw_iron", "minecraft:heart_of_the_sea",
                "create:andesite_alloy")) {
            assertFalse(item(id).harvestable(), id);
        }
        for (long seed = 0; seed < 300; seed++) {
            ContractDraft d = draw(pools, ContractPeriod.DAILY, 3, Set.of(), 0, seed).orElseThrow();
            if (d.type() == ContractType.HARVEST) {
                assertTrue(item(d.target()).harvestable(), d.target());
            }
        }
    }

    @Test
    void recettesReversiblesRestentEnLivraison() {
        ContentSnapshot s = FixtureLoader.snapshot();
        List<RecipeEntry> recipes = new ArrayList<>(s.recipes());
        recipes.add(new RecipeEntry("minecraft:iron_ingot_from_block", "minecraft:crafting",
                Set.of("minecraft:iron_ingot"), List.of(new InputSpec.Items(Set.of("minecraft:iron_block")))));
        ContractPools built = PoolBuilder.build(new ContentSnapshot(s.items(), s.itemTags(), s.fluidTags(), recipes,
                s.loot(), s.world(), s.tradeResults(), s.blockItem(), s.blockTags()), FixtureLoader.filters(), DIFF);
        for (PoolTarget t : built.items()) {
            if (t.id().equals("minecraft:iron_ingot") || t.id().equals("minecraft:iron_block")) {
                assertFalse(t.harvestable(), t.id());
            }
        }
    }

    @Test
    void cultureMureCompteeMemeAvecUneBotte() {
        ContentSnapshot s = FixtureLoader.snapshot();
        Map<String, Set<String>> blockTags = new HashMap<>(s.blockTags());
        blockTags.put(HarvestSources.CROPS, Set.of("minecraft:iron_ore"));
        List<RecipeEntry> recipes = new ArrayList<>(s.recipes());
        recipes.add(new RecipeEntry("minecraft:raw_iron_block", "minecraft:crafting",
                Set.of("minecraft:raw_iron_block"), List.of(new InputSpec.Items(Set.of("minecraft:raw_iron")))));
        recipes.add(new RecipeEntry("minecraft:raw_iron", "minecraft:crafting",
                Set.of("minecraft:raw_iron"), List.of(new InputSpec.Items(Set.of("minecraft:raw_iron_block")))));
        ContractPools built = PoolBuilder.build(new ContentSnapshot(s.items(), s.itemTags(), s.fluidTags(), recipes,
                s.loot(), s.world(), s.tradeResults(), s.blockItem(), blockTags), FixtureLoader.filters(), DIFF);
        assertTrue(built.items().stream().filter(t -> t.id().equals("minecraft:raw_iron")).findFirst().orElseThrow()
                .harvestable());
    }

    @Test
    void acteDeLaDimension() {
        assertEquals(2, item("minecraft:soul_sand").act());
        assertEquals(2, item("minecraft:blaze_rod").act(), "un mob de spawner qui ne naît qu'au Nether");
        assertEquals(1, item("minecraft:rotten_flesh").act());
        assertEquals(2, mob("minecraft:blaze").act());
        assertEquals(1, mob("minecraft:zombie").act());
        assertEquals(2, mob("minecraft:wither").act(), "ses ingrédients viennent du Nether");

        JsonObject json = FixtureLoader.raw("filters.json").getAsJsonObject();
        json.getAsJsonArray("allowed_dimensions").add("minecraft:the_end");
        ContractPools withEnd = PoolBuilder.build(FixtureLoader.snapshot(), FilterConfig.parse(json), DIFF);
        assertEquals(3, withEnd.bosses().stream().filter(t -> t.id().equals("minecraft:ender_dragon")).findFirst()
                .orElseThrow().act(), "boss_dimensions");
    }

    private PoolTarget mob(String id) {
        return java.util.stream.Stream.concat(pools.entities().stream(), pools.bosses().stream())
                .filter(t -> t.id().equals(id)).findFirst().orElseThrow(() -> new AssertionError(id));
    }

    @Test
    void poolVideDonneRien() {
        assertTrue(draw(ContractPools.EMPTY, ContractPeriod.DAILY, 3, Set.of(), 1.0, 1).isEmpty());
    }

    @Test
    void deterministeAGraineEgale() {
        assertEquals(draw(pools, ContractPeriod.WEEKLY, 3, Set.of(), 0.25, 42),
                draw(pools, ContractPeriod.WEEKLY, 3, Set.of(), 0.25, 42));
    }
}
