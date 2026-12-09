package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.spawn.SpawnBlocks;
import fr.eriniumgroup.skyzer.spawn.entity.SpawnEntities;
import fr.eriniumgroup.skyzer.spawn.event.DemoEvent;
import fr.eriniumgroup.skyzer.spawn.event.WorldEventRegistry;
import fr.eriniumgroup.skyzer.spawn.tavern.*;
import fr.eriniumgroup.skyzer.spawn.welcome.WelcomeSeen;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Présentoir, accueil, événements du monde, rumeurs et taverne (M12bis, tâches 20 à 24). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpawnExtrasGameTests {

    private static final int Y0 = 150;

    private SpawnExtrasGameTests() {}

    private static BlockPos centre(GameTestHelper h) {
        BlockPos a = h.absolutePos(new BlockPos(1, 0, 1));
        return new BlockPos(a.getX(), Y0, a.getZ());
    }

    private static void plateforme(GameTestHelper h) {
        BlockPos c = centre(h);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                h.getLevel().setBlock(c.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 2);
                for (int dy = 0; dy <= 4; dy++) {
                    h.getLevel().setBlock(c.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }

    private static ServerPlayer joueur(GameTestHelper h, String prefix) {
        return TestPlayers.join(h, prefix + Integer.toString(new java.util.Random().nextInt(1_000_000), 36));
    }

    @GameTest(template = "empty3x3x3", batch = "extra_presentoir", timeoutTicks = 100)
    public static void presentoirOuvreKits(GameTestHelper h) {
        plateforme(h);
        BlockPos c = centre(h);
        h.getLevel().setBlock(c, SpawnBlocks.PRESENTOIR.get().defaultBlockState(), 2);
        ServerPlayer p = joueur(h, "Pk");
        p.teleportTo(h.getLevel(), c.getX() + 0.5, c.getY(), c.getZ() + 2.5, 0, 0);
        var res = h.getLevel().getBlockState(c).use(h.getLevel(), p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(c), net.minecraft.core.Direction.UP, c, false));
        var pos = WebSessions.pos(p);
        var ecran = WebSessions.current(p);
        h.getLevel().setBlock(c, Blocks.AIR.defaultBlockState(), 2);
        TestPlayers.leave(p);
        if (pos.isEmpty() || !pos.get().equals(c) || ecran.isEmpty()) {
            h.fail("écran " + ecran + ", position " + pos + " (attendu " + c + "), résultat " + res);
        } else {
            h.succeed();
        }
    }

    @GameTest(template = "empty3x3x3", batch = "extra_accueil")
    public static void accueilUneSeuleFois(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        WelcomeSeen seen = WelcomeSeen.get(h.getLevel().getServer());
        boolean premiere = seen.markFirst(id), seconde = seen.markFirst(id);
        if (!premiere || seconde || !seen.has(id)) {
            h.fail("première " + premiere + ", seconde " + seconde);
        } else {
            h.succeed();
        }
    }

    @GameTest(template = "empty3x3x3", batch = "extra_evenement", timeoutTicks = 100)
    public static void evenementDemarreParCommande(GameTestHelper h) {
        var server = h.getLevel().getServer();
        boolean ajoute = WorldEventRegistry.get(DemoEvent.ID).isEmpty();
        if (ajoute) {
            WorldEventRegistry.register(new DemoEvent());
        }
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "skz event start " + DemoEvent.ID);
        boolean enCours = WorldEventRegistry.get(DemoEvent.ID).orElseThrow().running();
        var statuts = WorldEventRegistry.statuses(server);
        boolean listed = statuts.stream().anyMatch(s -> s.id().equals(DemoEvent.ID) && s.state() == fr.eriniumgroup.skyzer.spawn.event.WorldEventStatus.State.RUNNING);
        if (ajoute) {
            WorldEventRegistry.unregister(DemoEvent.ID);
        }
        if (!enCours || !listed) {
            h.fail("événement en cours " + enCours + ", listé RUNNING " + listed);
        } else {
            h.succeed();
        }
    }

    private static final class SourceEssai implements RumorSource {
        @Override
        public String id() {
            return "essai";
        }

        @Override
        public List<Rumor> rumors(net.minecraft.server.level.ServerLevel l, BlockPos p, RandomSource r) {
            return List.of(new Rumor("essai", Component.literal("vague"), Component.literal("précis"), 500));
        }
    }

    @GameTest(template = "empty3x3x3", batch = "extra_rumeurs", timeoutTicks = 100)
    public static void rumeurIndicePayant(GameTestHelper h) {
        var server = h.getLevel().getServer();
        RumorSources.register(new SourceEssai());
        String ancien = System.nanoTime() + "";
        RumorBoard.day = () -> "essai-" + ancien;
        try {
            RumorBoard board = RumorBoard.get(server);
            board.ensureToday(h.getLevel(), centre(h));
            int index = -1;
            for (int i = 0; i < board.rumors().size(); i++) {
                if (board.rumors().get(i).sourceId().equals("essai")) {
                    index = i;
                }
            }
            if (index < 0) {
                h.fail("rumeur d'essai absente du tableau (" + board.rumors().size() + " rumeurs)");
                return;
            }
            ServerPlayer riche = joueur(h, "Rr"), pauvre = joueur(h, "Rp");
            EconomyService eco = EconomyService.get(server);
            eco.credit(riche.getUUID(), 10_000, TxType.REWARD, "test:rumeur");
            long avant = eco.balance(riche.getUUID());
            boolean achat = RumorScreen.buy(riche, centre(h), index);
            boolean encore = RumorScreen.buy(riche, centre(h), index);
            boolean refus = RumorScreen.buy(pauvre, centre(h), index);
            boolean ok = achat && !encore && !refus && eco.balance(riche.getUUID()) == avant - 500
                    && board.isRevealed(riche.getUUID(), index) && !board.isRevealed(pauvre.getUUID(), index);
            TestPlayers.leave(riche);
            TestPlayers.leave(pauvre);
            if (!ok) {
                h.fail("achat " + achat + ", deuxième " + encore + ", sans argent " + refus + ", solde " + eco.balance(riche.getUUID()) + " (avant " + avant + ")");
            } else {
                h.succeed();
            }
        } finally {
            RumorSources.unregister("essai");
            RumorBoard.day = () -> java.time.LocalDate.now().toString();
        }
    }

    @GameTest(template = "empty3x3x3", batch = "extra_taverne", timeoutTicks = 100)
    public static void tavernAchatAtomique(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var catalogue = TavernCatalog.entries(TavernConfig.maxEffectTicks());
        if (catalogue.isEmpty()) {
            h.fail("catalogue de la taverne vide (taverne.json par défaut non installé ?)");
            return;
        }
        TavernEntry e = catalogue.get(0);
        ServerPlayer riche = joueur(h, "Tr"), pauvre = joueur(h, "Tp");
        EconomyService eco = EconomyService.get(server);
        eco.credit(riche.getUUID(), 100_000, TxType.REWARD, "test:taverne");
        long avant = eco.balance(riche.getUUID());
        boolean achat = TavernScreen.buy(riche, e.id(), 2);
        boolean refus = TavernScreen.buy(pauvre, e.id(), 2);
        boolean inconnu = TavernScreen.buy(riche, "n_existe_pas", 1);
        boolean horsLimite = TavernScreen.buy(riche, e.id(), 99);
        int objets = riche.getInventory().countItem(e.drink() ? SpawnBlocks.TAVERN_DRINK.get() : SpawnBlocks.TAVERN_MEAL.get());
        boolean ok = achat && !refus && !inconnu && !horsLimite && objets == 2 && eco.balance(riche.getUUID()) == avant - 2 * e.priceCents()
                && pauvre.getInventory().isEmpty();
        TestPlayers.leave(riche);
        TestPlayers.leave(pauvre);
        if (!ok) {
            h.fail("achat " + achat + ", sans argent " + refus + ", inconnu " + inconnu + ", hors limite " + horsLimite + ", objets " + objets);
        } else {
            h.succeed();
        }
    }

    @GameTest(template = "empty3x3x3", batch = "extra_aubergiste")
    public static void aubergisteInvulnerable(GameTestHelper h) {
        plateforme(h);
        BlockPos c = centre(h);
        Aubergiste a = SpawnEntities.AUBERGISTE.get().create(h.getLevel());
        a.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0);
        h.getLevel().addFreshEntity(a);
        float avant = a.getHealth();
        a.hurt(h.getLevel().damageSources().generic(), 1000);
        boolean intact = a.getHealth() == avant && a.isAlive();
        a.hurt(h.getLevel().damageSources().genericKill(), 1000);
        boolean tuable = !a.isAlive();
        a.discard();
        if (!intact || !tuable) {
            h.fail("intact après coup " + intact + ", tué par /kill " + tuable);
        } else {
            h.succeed();
        }
    }
}
