package fr.eriniumgroup.skyzer.gametest.domain;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.domain.DomainOwner;
import fr.eriniumgroup.skyzer.domain.DomainResult;
import fr.eriniumgroup.skyzer.domain.DomainService;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Banc d'essai commun (E10) : un étranger tente, puis le propriétaire (le témoin, qui doit réussir). Chaque cas est joué
 * chez nous et, s'il est là, chez FTB Chunks ; le compte rendu est écrit dans un fichier {@code banc-*.md} du dossier de jeu.
 */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BenchGameTests {

    private static final String T = "empty3x3x3";

    private static final BenchTerritory DOMAIN = new BenchTerritory() {
        @Override
        public String name() {
            return "Domaines";
        }

        @Override
        public void protect(ServerPlayer owner, ServerLevel level, BlockPos center) {
            DomainResult r = DomainService.get(level.getServer()).staffGive(DomainOwner.player(owner.getUUID()), level, center);
            if (!r.ok()) {
                throw new IllegalStateException("Domaine refusé : " + r.key());
            }
        }

        @Override
        public void release(ServerPlayer owner, ServerLevel level, BlockPos center) {
            DomainService.get(level.getServer()).atBeacon(level, center).ifPresent(d -> DomainService.get(level.getServer()).staffRelease(d, "essai"));
        }
    };

    private BenchGameTests() {}

    @GameTest(template = T, batch = "domain_bench_vanilla", timeoutTicks = 6000)
    public static void domain_bench_vanilla(GameTestHelper h) {
        run(h, "Jeu de base", BenchVanilla.cases());
    }

    @GameTest(template = T, batch = "domain_bench_create", timeoutTicks = 6000)
    public static void domain_bench_create(GameTestHelper h) {
        run(h, "Create", BenchCreate.cases());
    }

    @GameTest(template = T, batch = "domain_bench_botania", timeoutTicks = 6000)
    public static void domain_bench_botania(GameTestHelper h) {
        run(h, "Botania", BenchBotania.cases());
    }

    /** Sans objet hors du pack : aucun de ces mods n'y est. */
    @GameTest(template = T, batch = "domain_bench_pack", timeoutTicks = 6000)
    public static void domain_bench_pack(GameTestHelper h) {
        List<BenchCase> cases = BenchPack.cases();
        if (cases.isEmpty()) {
            h.succeed();
            return;
        }
        run(h, "Mods du pack", cases);
    }

    /** Joue les cas l'un après l'autre : les joueurs de l'essai ne sont qu'à un endroit à la fois. */
    static void run(GameTestHelper h, String title, List<BenchCase> cases) {
        ServerPlayer owner = join(h, "BancMaitre"), stranger = join(h, "BancIntrus");
        List<BenchTerritory> territories = new ArrayList<>(List.of(DOMAIN));
        if (ModList.get().isLoaded("ftbchunks")) {
            territories.add(new fr.eriniumgroup.skyzer.compat.ftbchunks.FtbBench());
        }
        Report report = new Report(title, territories);
        next(h, owner, stranger, territories, cases, 0, report);
    }

    private static ServerPlayer join(GameTestHelper h, String name) {
        ServerPlayer p = TestPlayers.join(h, name);
        p.setGameMode(GameType.SURVIVAL);
        p.setInvulnerable(true);
        return p;
    }

    private static void next(GameTestHelper h, ServerPlayer owner, ServerPlayer stranger, List<BenchTerritory> territories, List<BenchCase> cases, int i, Report report) {
        if (i == cases.size()) {
            TestPlayers.leave(owner);
            TestPlayers.leave(stranger);
            report.write(h.getLevel());
            if (!report.failures.isEmpty()) {
                throw new GameTestAssertException(String.join(" ; ", report.failures));
            }
            h.succeed();
            return;
        }
        BenchCase c = cases.get(i);
        List<BenchSite> sites = new ArrayList<>();
        for (BenchTerritory t : territories) {
            sites.add(new BenchSite(h.getLevel(), t, owner, stranger));
            if (c.witness()) {
                sites.add(new BenchSite(h.getLevel(), t, owner, owner));
            }
        }
        sites.forEach(c.setup());
        h.runAfterDelay(8, () -> {
            for (BenchSite s : sites) {
                try {
                    c.act().accept(s);
                } catch (RuntimeException e) {
                    SkyzerBeyond.LOGGER.error("[banc] « {} » n'a pas pu être joué", c.id(), e);
                    s.memo.put("erreur", e.toString());
                }
            }
            h.runAfterDelay(c.ticks(), () -> {
                for (BenchSite s : sites) {
                    report.add(c, s, s.memo.containsKey("erreur") ? null : c.happened().test(s));
                    s.close();
                }
                next(h, owner, stranger, territories, cases, i + 1, report);
            });
        });
    }

    /** Une ligne par cas ; seule notre protection peut faire échouer l'essai. */
    private static final class Report {
        final List<String> failures = new ArrayList<>();
        private final List<String> lines = new ArrayList<>();
        private final String title;
        private final List<BenchTerritory> territories;
        private BenchCase current;
        private final StringBuilder row = new StringBuilder();

        Report(String title, List<BenchTerritory> territories) {
            this.title = title;
            this.territories = territories;
        }

        void add(BenchCase c, BenchSite s, Boolean happened) {
            if (current != c) {
                flush();
                current = c;
            }
            boolean ours = s.territory == DOMAIN;
            String cell = happened == null ? "**non joué**" : s.stranger ? happened ? "**passe**" : "bloqué" : happened ? "réussit" : "**bloqué**";
            row.append(" | ").append(cell);
            if (!s.stranger || !c.witness()) {
                row.append(c.witness() ? "" : " | sans objet");
            }
            // dans le pack, un autre mod peut l'interdire à tous (feu, explosions) : ce n'est pas une faute de nos Domaines
            boolean packRule = net.minecraftforge.fml.loading.FMLEnvironment.production && !s.stranger && happened != null;
            if (ours && !packRule && (happened == null || happened == s.stranger)) {
                failures.add(c.id() + (happened == null ? " : non joué" : s.stranger ? " : l'étranger passe" : " : le propriétaire est bloqué"));
            }
        }

        private void flush() {
            if (current != null) {
                lines.add("| " + current.id() + row + " |");
                row.setLength(0);
            }
        }

        void write(ServerLevel level) {
            flush();
            StringBuilder head = new StringBuilder("## " + title + "\n\n| Cas"), sep = new StringBuilder("|---");
            territories.forEach(t -> {
                head.append(" | ").append(t.name()).append(" : étranger | ").append(t.name()).append(" : propriétaire");
                sep.append("|---|---");
            });
            String text = head + " |\n" + sep + "|\n" + String.join("\n", lines) + "\n\n";
            SkyzerBeyond.LOGGER.info("[banc]\n{}", text);
            try {
                Files.writeString(Path.of("banc-" + title.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "-") + ".md"), text);
            } catch (IOException e) {
                SkyzerBeyond.LOGGER.error("[banc] compte rendu non écrit", e);
            }
        }
    }
}
