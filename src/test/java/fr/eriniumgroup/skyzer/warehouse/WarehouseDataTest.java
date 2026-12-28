package fr.eriniumgroup.skyzer.warehouse;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Un bloc sans butin disparaît quand on le casse, sans recette il ne s'obtient pas : rien d'autre ne le signale. */
class WarehouseDataTest {

    private static final Path MAIN = Path.of("src/main/resources"), DATA = MAIN.resolve("data");

    /** Racks, Cuves, Casiers, compacteurs, façades et Garage rendent leur objet par le code. */
    private static List<String> blocks() throws IOException {
        try (Stream<Path> files = Files.list(MAIN.resolve("assets/skyzer_beyond/blockstates"))) {
            return files.map(p -> p.getFileName().toString().replace(".json", "")).filter(n -> n.startsWith("warehouse_") && !n.matches("warehouse_(rack|tank|locker|compactor|facade|garage).*")).sorted().toList();
        }
    }

    @Test
    void everyBlockGivesItselfBack() throws IOException {
        assertFalse(blocks().isEmpty());
        assertEquals(List.of(), blocks().stream().filter(b -> !Files.exists(DATA.resolve("skyzer_beyond/loot_tables/blocks/" + b + ".json"))).toList());
    }

    @Test
    void everyBlockIsMinedWithAPickaxe() throws IOException {
        String tag = Files.readString(DATA.resolve("minecraft/tags/blocks/mineable/pickaxe.json"));
        assertEquals(List.of(), blocks().stream().filter(b -> !tag.contains("\"skyzer_beyond:" + b + "\"")).toList());
    }

    @Test
    void everyBlockCanBeMade() throws IOException {
        StringBuilder all = new StringBuilder();
        try (Stream<Path> files = Files.list(DATA.resolve("skyzer_beyond/recipes/warehouse"))) {
            for (Path p : files.toList()) {
                all.append(Files.readString(p).replaceAll("(?s)^.*\"result\"", ""));
            }
        }
        assertEquals(List.of(), blocks().stream().filter(b -> !all.toString().contains("\"skyzer_beyond:" + b + "\"")).toList());
    }
}
