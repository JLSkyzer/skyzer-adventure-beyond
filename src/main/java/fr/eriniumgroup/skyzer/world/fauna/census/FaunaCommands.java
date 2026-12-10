package fr.eriniumgroup.skyzer.world.fauna.census;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.persistence.AtomicFiles;
import fr.eriniumgroup.skyzer.core.persistence.WorldPaths;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** {@code /skz fauna census [rayon]} (staff) : l'outil de mesure du critère 47. */
public final class FaunaCommands {

    private static final int DEFAULT_RADIUS = 128;
    private static final int MAX_RADIUS = 512;
    /** Taille au-delà de laquelle le CSV n'est plus complété. */
    private static final long MAX_CSV_BYTES = 1_000_000;

    private FaunaCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(SkzRoot.literal().then(Commands.literal("fauna").requires(Perms.command("skz.fauna", false))
                .then(Commands.literal("census").executes(c -> census(c.getSource(), DEFAULT_RADIUS))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(16, MAX_RADIUS))
                                .executes(c -> census(c.getSource(),
                                        IntegerArgumentType.getInteger(c, "radius")))))));
    }

    private static int census(CommandSourceStack src, int radius) {
        ServerLevel level = src.getLevel();
        Vec3 center = src.getPosition();
        CensusReport report = new CensusReport();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof Mob && entity.position().distanceToSqr(center) <= (double) radius * radius) {
                var key = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
                if (key != null) {
                    report.add(entity.getType().getCategory().getName(), key.getNamespace());
                }
            }
        }
        NaturalSpawner.SpawnState state = level.getChunkSource().getLastSpawnState();
        for (MobCategory category : new MobCategory[] {MobCategory.MONSTER, MobCategory.CREATURE, MobCategory.AMBIENT}) {
            int global = state == null ? 0 : state.getMobCategoryCounts().getInt(category);
            // plafond vanilla : maximum de la catégorie × chunks d'apparition / 289 (17 × 17)
            int cap = state == null ? 0 : category.getMaxInstancesPerChunk() * state.getSpawnableChunkCount() / 289;
            String name = category.getName();
            src.sendSuccess(() -> Texts.tr("fauna.command.census", name, global, cap, report.count(name, true),
                    report.count(name, false)), false);
        }
        try {
            Path file = WorldPaths.of(src.getServer(), "fauna").resolve("census.csv");
            String old = Files.isRegularFile(file) ? Files.readString(file, StandardCharsets.UTF_8)
                    : "tick,monster_autres,monster_nous,creature_autres,creature_nous,ambient_autres,ambient_nous\n";
            if (old.length() < MAX_CSV_BYTES) {
                AtomicFiles.write(file, old + report.toCsvLine(level.getGameTime()) + "\n");
            }
        } catch (IOException | IllegalStateException e) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] recensement : écriture du CSV impossible", e);
            src.sendFailure(Texts.tr("fauna.command.census_failed"));
            return 0;
        }
        return 1;
    }
}
