package fr.eriniumgroup.skyzer.gametest.contracts;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.contracts.collect.ContractPoolCache;
import fr.eriniumgroup.skyzer.contracts.command.ContractsCommands;
import fr.eriniumgroup.skyzer.contracts.gen.ContractPools;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/** Le générateur sur le contenu réellement chargé (M8). Les pools sont vidés après chaque essai. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GeneratorGameTests {

    private static final String EMPTY = "empty3x3x3";

    private GeneratorGameTests() {}

    private static ContractPools build(GameTestHelper h) {
        try {
            return ContractPoolCache.rebuild(h.getLevel().getServer()).get(120, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException("pools non construits", e);
        }
    }

    @GameTest(template = EMPTY, batch = "ctr_gen_pools", timeoutTicks = 3000)
    public static void poolsExcludeCreativeAndCommand(GameTestHelper h) {
        try {
            ContractPools pools = build(h);
            if (pools.items().isEmpty()) {
                h.fail("aucun objet récoltable");
                return;
            }
            var bad = pools.items().stream().filter(t -> t.id().contains("command_block")
                    || t.id().contains("creative") || t.id().equals("minecraft:barrier")
                    || t.id().equals("minecraft:knowledge_book") || t.id().endsWith("_spawn_egg")).map(t -> t.id()).limit(10).toList();
            if (!bad.isEmpty()) {
                h.fail("objets interdits dans les pools : " + bad);
                return;
            }
            h.succeed();
        } finally {
            ContractPoolCache.clear();
        }
    }

    @GameTest(template = EMPTY, batch = "ctr_gen_report", timeoutTicks = 3000)
    public static void reportFileIsWritten(GameTestHelper h) {
        try {
            build(h);
            Path file = ContractsCommands.writeReport(h.getLevel().getServer());
            if (file == null || !Files.isRegularFile(file)) {
                h.fail("rapport non écrit");
                return;
            }
            h.succeed();
        } finally {
            ContractPoolCache.clear();
        }
    }

    @GameTest(template = EMPTY, batch = "ctr_gen_time", timeoutTicks = 3000)
    public static void buildIsTimed(GameTestHelper h) {
        try {
            ContractPools pools = build(h);
            if (pools.builtAtMs() <= 0) {
                h.fail("construction non datée");
                return;
            }
            h.succeed();
        } finally {
            ContractPoolCache.clear();
        }
    }
}
