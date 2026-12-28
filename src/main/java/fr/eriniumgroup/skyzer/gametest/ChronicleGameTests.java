package fr.eriniumgroup.skyzer.gametest;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.ChronicleRepository;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesConfig;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesContent;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.chronicles.ClaimResult;
import fr.eriniumgroup.skyzer.chronicles.LoadReport;
import fr.eriniumgroup.skyzer.chronicles.book.BookActions;
import fr.eriniumgroup.skyzer.chronicles.book.BookJson;
import fr.eriniumgroup.skyzer.chronicles.book.BookTab;
import fr.eriniumgroup.skyzer.chronicles.book.BookTabs;
import fr.eriniumgroup.skyzer.chronicles.book.StarterBook;
import fr.eriniumgroup.skyzer.chronicles.model.Chapter;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.objective.QuestEvent;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestStatus;
import fr.eriniumgroup.skyzer.chronicles.team.TeamResolver;
import fr.eriniumgroup.skyzer.chronicles.team.TeamResolvers;
import fr.eriniumgroup.skyzer.chronicles.tracking.PossessionTicker;
import fr.eriniumgroup.skyzer.chronicles.tracking.QuestEvents;
import fr.eriniumgroup.skyzer.chronicles.tracking.VisitTicker;
import fr.eriniumgroup.skyzer.core.progress.ActProvider;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.web.WebJsonMergePatch;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static fr.eriniumgroup.skyzer.gametest.ChronicleTestData.after;
import static fr.eriniumgroup.skyzer.gametest.ChronicleTestData.quest;

/** Chroniques (M7) : dépôt, progression, réclamations, suivi des objectifs, livre. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ChronicleGameTests {

    private static final String BOX = "{'type':'checkbox'}";
    private static final String COINS = "'rewards':[{'type':'eclats','cents':500}],";

    private ChronicleGameTests() {}

    private static ChroniclesService service(GameTestHelper h) {
        return ChroniclesService.get(h.getLevel().getServer());
    }

    private static ServerPlayer join(GameTestHelper h, String name) {
        return TestPlayers.join(h, name + (System.nanoTime() % 100_000));
    }

    private static long balance(ServerPlayer p) {
        return EconomyService.get(p.server).balance(p.getUUID());
    }

    /** Équipe fixe formée des joueurs donnés. */
    private static TeamResolver team(UUID key, ServerPlayer... players) {
        Set<UUID> members = new LinkedHashSet<>();
        for (ServerPlayer p : players) {
            members.add(p.getUUID());
        }
        return new TeamResolver() {
            @Override
            public UUID teamOf(UUID player) {
                return members.contains(player) ? key : player;
            }

            @Override
            public Set<UUID> members(UUID teamKey) {
                return teamKey.equals(key) ? members : Set.of(teamKey);
            }

            @Override
            public Collection<ServerPlayer> onlineMembers(MinecraftServer server, UUID teamKey) {
                return members(teamKey).stream().map(server.getPlayerList()::getPlayer).filter(java.util.Objects::nonNull).toList();
            }
        };
    }

    @GameTest(template = "empty3x3x3", batch = "chron_roundtrip")
    public static void questWithRewardsRoundTrips(GameTestHelper h) {
        Quest q = quest("gt_rt", BOX, "'rewards':[{'type':'item','item':'minecraft:bread','count':4},"
                + "{'type':'reward_table','table':'gt_table','rolls':2},{'type':'xp','points':10}],");
        var json = Quest.CODEC.encodeStart(JsonOps.INSTANCE, q).result().orElseThrow();
        h.assertTrue(q.equals(Quest.CODEC.parse(JsonOps.INSTANCE, json).result().orElseThrow()), "aller-retour différent");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_broken")
    public static void brokenChapterIsSkippedAndNeverOverwritten(GameTestHelper h) {
        try {
            Path dir = Files.createTempDirectory("skz-chronicles");
            Path chapter = dir.resolve("chapters/gt_broken/chapter.json");
            Files.createDirectories(chapter.getParent());
            Files.writeString(chapter, "{ pas du json");
            ChronicleRepository repo = new ChronicleRepository(dir);
            LoadReport report = repo.reload();
            h.assertTrue(report.chapters() == 0 && report.errors().size() == 1, "chapitre cassé non signalé");
            h.assertTrue(repo.brokenFiles().contains("chapters/gt_broken/chapter.json"), "fichier cassé non retenu");
            boolean refused = false;
            try {
                repo.saveChapter(ChronicleTestData.decode(Chapter.CODEC, "{'id':'gt_broken','title':'t','description':'d',"
                        + "'icon':{'item':'minecraft:book'},'group':'g'}"));
            } catch (IllegalStateException expected) {
                refused = true;
            }
            h.assertTrue(refused, "écriture d'un fichier cassé acceptée");
            h.assertTrue(Files.readString(chapter).equals("{ pas du json"), "fichier cassé réécrit");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_disabled")
    public static void disabledChroniclesAreInert(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_off", "{'type':'command'}", COINS));
        ServerPlayer p = join(h, "ChOff");
        try {
            ChroniclesConfig.ENABLED.set(false);
            h.assertFalse(service(h).completeCommandObjective(p, "gt_off", null), "progression malgré l'arrêt");
            h.assertTrue(service(h).claim(p, "gt_off") == ClaimResult.NOT_COMPLETE, "réclamation malgré l'arrêt");
            h.assertFalse(BookActions.openBook(p), "livre ouvert malgré l'arrêt");
            boolean wasGiven = service(h).data().starterBookGiven.contains(p.getUUID());
            h.assertFalse(StarterBook.grantIfFirst(p), "livre donné malgré l'arrêt");
            h.assertTrue(wasGiven == service(h).data().starterBookGiven.contains(p.getUUID()), "don marqué malgré l'arrêt");
        } finally {
            ChroniclesConfig.ENABLED.set(true);
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_solo")
    public static void soloResolverIsPlayerItself(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        TeamResolver solo = new fr.eriniumgroup.skyzer.chronicles.team.SoloTeamResolver();
        h.assertTrue(solo.teamOf(id).equals(id) && solo.members(id).equals(Set.of(id)), "résolveur solo");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_act")
    public static void actProviderReadsChronicles(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_act", "{'type':'command'}", "'sets_act':2,"));
        ServerPlayer p = join(h, "ChAct");
        try {
            MinecraftServer server = h.getLevel().getServer();
            h.assertTrue(ActProvider.currentAct(server, p.getUUID()) == 1, "Acte initial");
            service(h).completeCommandObjective(p, "gt_act", null);
            h.assertTrue(ActProvider.currentAct(server, p.getUUID()) == 2, "Acte après la quête");
            service(h).setActOverride(p.getUUID(), 3);
            h.assertTrue(ActProvider.currentAct(server, p.getUUID()) == 3, "Acte imposé");
            service(h).setActOverride(p.getUUID(), 0);
            h.assertTrue(ActProvider.currentAct(server, p.getUUID()) == 2, "Acte rendu au calcul");
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    /** Le Nether ouvre l'Acte 2, l'espace l'Acte 3, et on ne redescend pas en rentrant. */
    @GameTest(template = "empty3x3x3", batch = "chron_act_travel")
    public static void travelOpensTheNextAct(GameTestHelper h) {
        ServerPlayer p = join(h, "ChVoyage");
        MinecraftServer server = h.getLevel().getServer();
        try {
            fr.eriniumgroup.skyzer.chronicles.tracking.VisitTicker.check(p);
            h.assertTrue(ActProvider.currentAct(server, p.getUUID()) == 1, "Acte initial");
            travel(p, server.getLevel(net.minecraft.world.level.Level.NETHER));
            h.assertTrue(ActProvider.currentAct(server, p.getUUID()) == 2, "Acte dans le Nether");
            travel(p, server.overworld());
            h.assertTrue(ActProvider.currentAct(server, p.getUUID()) == 2, "Acte perdu en rentrant");
            var saved = service(h).data().save(new net.minecraft.nbt.CompoundTag());
            h.assertTrue(Integer.valueOf(2).equals(fr.eriniumgroup.skyzer.chronicles.progress.ChroniclesData.load(saved)
                    .reachedAct.get(p.getUUID())), "Acte non enregistré");
            h.assertTrue(fr.eriniumgroup.skyzer.chronicles.ChroniclesConfig.actOf(new net.minecraft.resources.ResourceLocation("ad_astra", "moon")) == 3
                    && fr.eriniumgroup.skyzer.chronicles.ChroniclesConfig.actOf(new net.minecraft.resources.ResourceLocation("the_end")) == 1, "Actes des mondes");
            service(h).reachAct(p, 3);
            h.assertTrue(ActProvider.currentAct(server, p.getUUID()) == 3, "Acte dans l'espace");
        } finally {
            service(h).data().reachedAct.remove(p.getUUID());
            TestPlayers.leave(p);
        }
        h.succeed();
    }

    private static void travel(ServerPlayer p, net.minecraft.server.level.ServerLevel to) {
        to.getChunk(0, 0);
        p.teleportTo(to, 8.5, 80, 8.5, 0, 0);
        fr.eriniumgroup.skyzer.chronicles.tracking.VisitTicker.check(p);
    }

    @GameTest(template = "empty3x3x3", batch = "chron_team")
    public static void progressIsSharedAndEachMemberClaimsOnce(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_team", "{'type':'command'}", COINS));
        ServerPlayer a = join(h, "ChTa");
        ServerPlayer b = join(h, "ChTb");
        try {
            TeamResolvers.overrideForTest(team(UUID.randomUUID(), a, b));
            h.assertTrue(service(h).completeCommandObjective(a, "gt_team", null), "objectif non validé");
            h.assertTrue(service(h).status(b.getUUID(), "gt_team") == QuestStatus.COMPLETE, "progression non partagée");
            long before = balance(a);
            h.assertTrue(service(h).claim(a, "gt_team") == ClaimResult.OK, "réclamation a");
            h.assertTrue(service(h).claim(a, "gt_team") == ClaimResult.ALREADY_CLAIMED, "double réclamation");
            h.assertTrue(balance(a) == before + 500, "récompense de a : " + (balance(a) - before));
            h.assertTrue(service(h).unclaimedCount(b.getUUID()) == 1, "b n'a plus sa récompense");
            h.assertTrue(service(h).claim(b, "gt_team") == ClaimResult.OK, "réclamation b");
            // la réclamation suit le joueur : changer d'équipe ne rend rien
            TeamResolvers.overrideForTest(team(UUID.randomUUID(), a));
            h.assertTrue(service(h).claim(a, "gt_team") == ClaimResult.NOT_COMPLETE, "autre équipe, rien d'accompli");
            service(h).completeCommandObjective(a, "gt_team", null);
            h.assertTrue(service(h).claim(a, "gt_team") == ClaimResult.ALREADY_CLAIMED, "récompense reprise en changeant d'équipe");
        } finally {
            TeamResolvers.overrideForTest(null);
            TestPlayers.leave(a);
            TestPlayers.leave(b);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_repeat")
    public static void repeatableRestartsAfterCooldown(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_rep", "{'type':'command'}",
                COINS + "'repeatable':true,'repeat_cooldown_seconds':60,"));
        ServerPlayer p = join(h, "ChRep");
        try {
            ChroniclesService.setClockForTest(Clock.fixed(Instant.ofEpochSecond(1_000_000), ZoneOffset.UTC));
            service(h).completeCommandObjective(p, "gt_rep", null);
            h.assertTrue(service(h).status(p.getUUID(), "gt_rep") == QuestStatus.COOLDOWN, "pas d'attente");
            h.assertTrue(service(h).claim(p, "gt_rep") == ClaimResult.OK, "réclamation");
            h.assertFalse(service(h).completeCommandObjective(p, "gt_rep", null), "refaite pendant l'attente");
            ChroniclesService.setClockForTest(Clock.fixed(Instant.ofEpochSecond(1_000_061), ZoneOffset.UTC));
            h.assertTrue(service(h).status(p.getUUID(), "gt_rep") == QuestStatus.AVAILABLE, "pas relancée");
            h.assertTrue(service(h).completeCommandObjective(p, "gt_rep", null), "seconde complétion refusée");
            h.assertTrue(service(h).claim(p, "gt_rep") == ClaimResult.OK, "seconde réclamation");
        } finally {
            ChroniclesService.setClockForTest(Clock.systemUTC());
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    private static void clockAt(long seconds) {
        ChroniclesService.setClockForTest(Clock.fixed(Instant.ofEpochSecond(seconds), ZoneOffset.UTC));
    }

    @GameTest(template = "empty3x3x3", batch = "chron_held")
    public static void repeatablePossessionMustBeReleasedBeforeCountingAgain(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_held", "{'type':'item','item':'minecraft:diamond','count':2}",
                COINS + "'repeatable':true,'repeat_cooldown_seconds':0,"));
        ServerPlayer p = join(h, "ChHeld");
        try {
            clockAt(2_000_000);
            p.getInventory().add(new ItemStack(Items.DIAMOND, 2));
            PossessionTicker.tick(p.server);
            h.assertTrue(service(h).claim(p, "gt_held") == ClaimResult.OK, "première réclamation");
            h.assertTrue(service(h).status(p.getUUID(), "gt_held") == QuestStatus.COOLDOWN, "délai minimum absent");
            clockAt(2_000_061);
            service(h).tick();
            PossessionTicker.tick(p.server);
            h.assertTrue(service(h).claim(p, "gt_held") == ClaimResult.ALREADY_CLAIMED,
                    "recompté sans avoir lâché les objets");
            p.getInventory().clearContent();
            PossessionTicker.tick(p.server);
            p.getInventory().add(new ItemStack(Items.DIAMOND, 2));
            PossessionTicker.tick(p.server);
            h.assertTrue(service(h).claim(p, "gt_held") == ClaimResult.OK, "pas recompté après les avoir repris");
        } finally {
            ChroniclesService.setClockForTest(Clock.systemUTC());
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_missing_reward")
    public static void claimIsNotMarkedWhenARewardIsGone(GameTestHelper h) {
        String command = "{'type':'command'}";
        ChronicleTestData.install(quest("gt_table_gone", command,
                "'rewards':[{'type':'eclats','cents':500},{'type':'reward_table','table':'gt_absente'}],"),
                quest("gt_item_gone", command, "'rewards':[{'type':'item','item':'gtabsent:rien','count':1}],"));
        ServerPlayer p = join(h, "ChGone");
        try {
            long before = balance(p);
            for (String id : List.of("gt_table_gone", "gt_item_gone")) {
                service(h).completeCommandObjective(p, id, null);
                h.assertTrue(service(h).claim(p, id) == ClaimResult.REWARD_UNAVAILABLE, "réclamée : " + id);
                h.assertTrue(service(h).claimable(p.getUUID(), id), "récompense perdue : " + id);
            }
            h.assertTrue(balance(p) == before, "récompense partielle donnée");
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_reeval")
    public static void editedObjectivesAreReevaluatedAndKeepTheirCounters(GameTestHelper h) {
        String iron = "{'type':'craft','item':'minecraft:iron_ingot','count':10}";
        String gold = "{'type':'craft','item':'minecraft:gold_ingot','count':10}";
        ChronicleTestData.install(quest("gt_edit", iron + "," + gold, ""));
        ServerPlayer p = join(h, "ChEdit");
        try {
            MinecraftForge.EVENT_BUS.post(new PlayerEvent.ItemSmeltedEvent(p, new ItemStack(Items.IRON_INGOT, 6)));
            ChronicleTestData.install(quest("gt_edit", gold + "," + iron, ""));
            var progress = service(h).progress(p.getUUID(), "gt_edit");
            h.assertTrue(progress.counter(0) == 0 && progress.counter(1) == 6, "compteurs décalés par le réordre");
            ChronicleTestData.install(quest("gt_edit", "{'type':'craft','item':'minecraft:iron_ingot','count':5}", ""));
            service(h).reevaluate();
            h.assertTrue(service(h).status(p.getUUID(), "gt_edit") == QuestStatus.COMPLETE, "quête restée bloquée");
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_repeat_team")
    public static void repeatableClaimsAreCountedPerTeam(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_rt_team", "{'type':'command'}",
                COINS + "'repeatable':true,'repeat_cooldown_seconds':60,"));
        ServerPlayer p = join(h, "ChRt");
        try {
            clockAt(3_000_000);
            TeamResolvers.overrideForTest(team(UUID.randomUUID(), p));
            service(h).completeCommandObjective(p, "gt_rt_team", null);
            h.assertTrue(service(h).claim(p, "gt_rt_team") == ClaimResult.OK, "équipe A");
            TeamResolvers.overrideForTest(team(UUID.randomUUID(), p));
            service(h).completeCommandObjective(p, "gt_rt_team", null);
            h.assertTrue(service(h).claim(p, "gt_rt_team") == ClaimResult.ALREADY_CLAIMED,
                    "changer d'équipe saute le délai");
            clockAt(3_000_061);
            h.assertTrue(service(h).claim(p, "gt_rt_team") == ClaimResult.OK, "récompense de l'équipe B perdue");
        } finally {
            ChroniclesService.setClockForTest(Clock.systemUTC());
            TeamResolvers.overrideForTest(null);
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_reset_team")
    public static void resetKeepsClaimsMadeInAnotherTeam(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_reset", "{'type':'command'}", COINS));
        ServerPlayer p = join(h, "ChReset");
        try {
            TeamResolver first = team(UUID.randomUUID(), p);
            TeamResolver second = team(UUID.randomUUID(), p);
            TeamResolvers.overrideForTest(first);
            service(h).completeCommandObjective(p, "gt_reset", null);
            h.assertTrue(service(h).claim(p, "gt_reset") == ClaimResult.OK, "première réclamation");
            TeamResolvers.overrideForTest(second);
            service(h).completeCommandObjective(p, "gt_reset", null);
            service(h).reset(p.getUUID(), null);
            service(h).completeCommandObjective(p, "gt_reset", null);
            h.assertTrue(service(h).claim(p, "gt_reset") == ClaimResult.ALREADY_CLAIMED, "double réclamation après reset");
            TeamResolvers.overrideForTest(first);
            service(h).reset(p.getUUID(), "gt_reset");
            service(h).completeCommandObjective(p, "gt_reset", null);
            h.assertTrue(service(h).claim(p, "gt_reset") == ClaimResult.OK, "reset sans effet sur sa propre équipe");
        } finally {
            TeamResolvers.overrideForTest(null);
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_size")
    public static void bookStateNeverExceedsOnePacket(GameTestHelper h) {
        String description = "x".repeat(3_900);
        Quest[] quests = new Quest[90];
        for (int i = 0; i < quests.length; i++) {
            quests[i] = ChronicleTestData.decode(Quest.CODEC, "{'id':'gt_big" + i + "','title':'t','description':{'fr_fr':'"
                    + description + "'},'icon':{'item':'minecraft:book'},'x':" + i + ",'y':0,'objectives':[" + BOX + "]}");
        }
        ChronicleTestData.install(quests);
        ServerPlayer p = join(h, "ChBig");
        try {
            int size = BookJson.forPlayer(p, null).toString().length();
            h.assertTrue(size < fr.eriniumgroup.skyzer.web.WebProtocol.MAX_STATE_CHARS, "état trop gros : " + size);
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_orphan")
    public static void orphanProgressSurvivesReload(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_orphan", "{'type':'command'}", ""));
        ServerPlayer p = join(h, "ChOrphan");
        try {
            service(h).completeCommandObjective(p, "gt_orphan", null);
            ChronicleTestData.install(quest("gt_other", BOX, ""));
            h.assertTrue(service(h).progress(p.getUUID(), "gt_orphan") != null, "progression orpheline perdue");
            var saved = service(h).data().save(new net.minecraft.nbt.CompoundTag());
            h.assertTrue(fr.eriniumgroup.skyzer.chronicles.progress.ChroniclesData.load(saved).teams
                    .get(p.getUUID()).get("gt_orphan").complete, "progression non relue");
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_craft")
    public static void craftObjectiveCountsCraftAndSmelt(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_craft", "{'type':'craft','item':'minecraft:iron_ingot','count':10}", ""));
        ServerPlayer p = join(h, "ChCraft");
        try {
            MinecraftForge.EVENT_BUS.post(new PlayerEvent.ItemCraftedEvent(p, new ItemStack(Items.IRON_INGOT, 3), new Inventory(p)));
            MinecraftForge.EVENT_BUS.post(new PlayerEvent.ItemSmeltedEvent(p, new ItemStack(Items.IRON_INGOT, 4)));
            h.assertTrue(service(h).progress(p.getUUID(), "gt_craft").counter(0) == 7, "compte fabrication et cuisson");
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_kill")
    public static void killObjectiveByArrowCounts(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_kill", "{'type':'kill','entity':'minecraft:zombie','count':3}", ""));
        ServerPlayer p = join(h, "ChKill");
        try {
            var zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
            Arrow arrow = new Arrow(h.getLevel(), p);
            zombie.hurt(p.damageSources().arrow(arrow, p), 1_000);
            h.assertTrue(service(h).progress(p.getUUID(), "gt_kill").counter(0) == 1, "kill à l'arc non compté");
            var other = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
            var fake = FakePlayerFactory.getMinecraft(h.getLevel());
            other.hurt(fake.damageSources().playerAttack(fake), 1_000);
            h.assertTrue(service(h).progress(fake.getUUID(), "gt_kill") == null, "un faux joueur progresse");
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_place")
    public static void cancelledPlaceDoesNotCount(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_place", "{'type':'place','block':'minecraft:stone','count':5}", ""));
        ServerPlayer p = join(h, "ChPlace");
        try {
            BlockPos at = new BlockPos(1, 1, 1);
            h.setBlock(at, Blocks.STONE);
            var snapshot = BlockSnapshot.create(h.getLevel().dimension(), h.getLevel(), h.absolutePos(at));
            var cancelled = new BlockEvent.EntityPlaceEvent(snapshot, Blocks.AIR.defaultBlockState(), p);
            cancelled.setCanceled(true);
            MinecraftForge.EVENT_BUS.post(cancelled);
            h.assertTrue(service(h).progress(p.getUUID(), "gt_place") == null, "pose annulée comptée");
            MinecraftForge.EVENT_BUS.post(new BlockEvent.EntityPlaceEvent(snapshot, Blocks.AIR.defaultBlockState(), p));
            h.assertTrue(service(h).progress(p.getUUID(), "gt_place").counter(0) == 1, "pose non comptée");
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_possession")
    public static void possessionTracksInventory(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_hold", "{'type':'item','item':'minecraft:diamond','count':5}", ""));
        ServerPlayer p = join(h, "ChHold");
        try {
            p.getInventory().add(new ItemStack(Items.DIAMOND, 3));
            PossessionTicker.tick(p.server);
            h.assertTrue(service(h).progress(p.getUUID(), "gt_hold").counter(0) == 3, "3 diamants non vus");
            p.getInventory().clearContent();
            PossessionTicker.tick(p.server);
            h.assertTrue(service(h).progress(p.getUUID(), "gt_hold").counter(0) == 3, "le meilleur total n'est pas gardé");
            p.getInventory().add(new ItemStack(Items.DIAMOND, 8));
            PossessionTicker.tick(p.server);
            h.assertTrue(service(h).status(p.getUUID(), "gt_hold") == QuestStatus.COMPLETE, "quête non accomplie");
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_command")
    public static void commandObjectiveCompletesOnlyCommandType(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_cmd", BOX + ",{'type':'command','id':'sig'}", ""));
        ServerPlayer p = join(h, "ChCmd");
        try {
            h.assertFalse(service(h).completeCommandObjective(p, "gt_cmd", "0"), "une case validée par commande");
            h.assertTrue(service(h).completeCommandObjective(p, "gt_cmd", "sig"), "objectif commande refusé");
            var progress = service(h).progress(p.getUUID(), "gt_cmd");
            h.assertTrue(progress.counter(0) == 0 && progress.counter(1) == 1 && !progress.complete, "mauvais compteurs");
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_structure")
    public static void visitStructureNeedsPieceAtPosition(GameTestHelper h) {
        ChronicleTestData.install(
                quest("gt_struct", "{'type':'visit_structure','structure':'minecraft:stronghold'}", ""),
                quest("gt_dim", "{'type':'visit_dimension','dimension':'minecraft:overworld'}", ""));
        ServerPlayer p = join(h, "ChVisit");
        try {
            VisitTicker.check(p);
            h.assertTrue(service(h).progress(p.getUUID(), "gt_struct") == null, "structure vue sans pièce");
            h.assertTrue(service(h).status(p.getUUID(), "gt_dim") == QuestStatus.COMPLETE, "dimension non vue");
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_starter")
    public static void starterBookOnSceauEventOnlyOnce(GameTestHelper h) {
        TestPlayers.starterBook = true;
        ServerPlayer p;
        try {
            p = join(h, "ChBook");
        } finally {
            TestPlayers.starterBook = false;
        }
        try {
            int books = p.getInventory().countItem(ChroniclesContent.CHRONICLES_BOOK.get());
            h.assertTrue(books == 1, "livre non donné à l'entrée : " + books);
            h.assertFalse(StarterBook.grantIfFirst(p), "livre donné deux fois");
        } finally {
            TestPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_demo")
    public static void demoDefinitionsLoadWithoutError(GameTestHelper h) {
        try {
            Path dir = Files.createTempDirectory("skz-demo");
            String index;
            try (var in = SkyzerBeyond.class.getResourceAsStream("/defaults/skyzer_beyond/index.txt")) {
                index = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            }
            for (String line : index.lines().map(String::strip).filter(l -> l.startsWith("chronicles/")).toList()) {
                Path target = dir.resolve(line.substring("chronicles/".length()));
                Files.createDirectories(target.getParent());
                try (var in = SkyzerBeyond.class.getResourceAsStream("/defaults/skyzer_beyond/" + line)) {
                    Files.write(target, in.readAllBytes());
                }
            }
            ChronicleRepository repo = new ChronicleRepository(dir);
            LoadReport report = repo.reload();
            h.assertTrue(report.errors().isEmpty() && report.warnings().isEmpty(),
                    "démonstration invalide : " + report.errors() + report.warnings());
            h.assertTrue(report.groups() == 3 && report.chapters() == 4 && report.quests() == 35 && report.rewardTables() == 1,
                    "contenu inattendu : " + report);
            h.assertTrue(repo.definitions().quests().get("prologue_signal").hiddenUntilUnlocked(), "signal non caché");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        h.succeed();
    }

    private static JsonObject quests(JsonObject book) {
        return book.getAsJsonObject("chapter").getAsJsonObject("quests");
    }

    @GameTest(template = "empty3x3x3", batch = "chron_hidden")
    public static void bookJsonOmitsLockedHiddenQuestAndItsLinks(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_a", BOX, ""),
                quest("gt_b", BOX, after("gt_a") + "'hidden_until_unlocked':true,"));
        ServerPlayer p = join(h, "ChHide");
        try {
            JsonObject book = BookJson.forPlayer(p, null);
            h.assertFalse(book.toString().contains("gt_b"), "quête cachée présente dans l'état");
            h.assertTrue(book.getAsJsonArray("chapters").get(0).getAsJsonObject().get("count").getAsInt() == 1,
                    "compte révélateur");
            BookActions.check(p, "gt_a", 0);
            JsonObject after = BookJson.forPlayer(p, null);
            h.assertTrue(quests(after).has("gt_b"), "quête non révélée");
            h.assertTrue(after.getAsJsonObject("chapter").getAsJsonArray("links").size() == 1, "lien absent");
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_patch")
    public static void bookProgressPatchMatchesFullState(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_a", BOX, ""), quest("gt_b", BOX, after("gt_a")),
                quest("gt_c", BOX, after("gt_a") + "'hidden_until_unlocked':true,"));
        ServerPlayer p = join(h, "ChPatch");
        try {
            JsonObject before = BookJson.forPlayer(p, ChronicleTestData.CHAPTER);
            BookActions.check(p, "gt_a", 0);
            JsonObject patch = BookJson.progressPatch(p, ChronicleTestData.CHAPTER, Set.of("gt_a"));
            var merged = WebJsonMergePatch.apply(before, patch);
            JsonObject expected = BookJson.forPlayer(p, ChronicleTestData.CHAPTER);
            h.assertTrue(merged.equals(expected), "différence : " + merged + " / " + expected);
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_deliver")
    public static void deliverRemovesOnlyWhatIsNeeded(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_give", "{'type':'item','item':'minecraft:iron_ingot','count':8,'consume':true}", ""));
        ServerPlayer p = join(h, "ChGive");
        try {
            p.getInventory().add(new ItemStack(Items.IRON_INGOT, 5));
            BookActions.deliver(p, "gt_give", 0);
            h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT) == 0, "livraison partielle");
            p.getInventory().add(new ItemStack(Items.IRON_INGOT, 20));
            BookActions.deliver(p, "gt_give", 0);
            h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT) == 17, "trop retiré : "
                    + p.getInventory().countItem(Items.IRON_INGOT));
            BookActions.deliver(p, "gt_give", 0);
            h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT) == 17, "retiré après la fin");
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_checklocked")
    public static void checkboxRejectedOnLockedQuest(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_a", BOX, ""), quest("gt_b", BOX, after("gt_a")));
        ServerPlayer p = join(h, "ChLock");
        try {
            BookActions.check(p, "gt_b", 0);
            h.assertTrue(service(h).progress(p.getUUID(), "gt_b") == null, "case d'une quête verrouillée cochée");
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_tabs")
    public static void tabsAreSortedDecoratedAndDeclarePrefix(GameTestHelper h) {
        BookTabs.register("gt_tab", BookActions.SCREEN, -1);
        ServerPlayer p = join(h, "ChTabs");
        try {
            List<BookTab> tabs = BookTabs.tabs();
            h.assertTrue(tabs.get(0).id().equals("gt_tab"), "onglets non triés");
            JsonObject init = BookTabs.decorate(p, BookActions.SCREEN, new JsonObject());
            h.assertTrue(init.getAsJsonArray("bookTabs").size() == tabs.size() && init.has("activeTab"), "décoration");
        } finally {
            BookTabs.unregisterForTest("gt_tab");
            TestPlayers.leave(p);
        }
        for (BookTab t : BookTabs.tabs()) {
            h.assertTrue(BookTabs.coversLabel(t), "préfixe d'onglet non déclaré par " + t.screen());
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_event")
    public static void modEventsAdvanceTheirObjective(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_ev", "{'type':'event','event':'shop_sold','count':2}", ""));
        ServerPlayer p = join(h, "ChEvent");
        try {
            QuestEvents.fire(p, QuestEvent.SHOP_BOUGHT);
            QuestEvents.fire(p, QuestEvent.SHOP_SOLD);
            h.assertTrue(service(h).progress(p.getUUID(), "gt_ev").counter(0) == 1, "mauvais événement compté");
            QuestEvents.fire(p, QuestEvent.SHOP_SOLD);
            h.assertTrue(service(h).status(p.getUUID(), "gt_ev") == QuestStatus.COMPLETE, "quête non accomplie");
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_readings")
    public static void carriedFluidStatisticAndPlaceAreRead(GameTestHelper h) {
        ServerPlayer p = join(h, "ChRead");
        try {
            var at = p.blockPosition();
            ChronicleTestData.install(
                    quest("gt_fluid", "{'type':'fluid','fluid':'minecraft:water','amount':2000}", ""),
                    quest("gt_stat", "{'type':'stat','stat':'minecraft:jump','value':3}", ""),
                    quest("gt_zone", "{'type':'zone','dimension':'minecraft:overworld','x':" + at.getX() + ",'y':" + at.getY()
                            + ",'z':" + at.getZ() + ",'radius':4}", ""),
                    quest("gt_far", "{'type':'zone','dimension':'minecraft:overworld','x':" + (at.getX() + 40) + ",'y':" + at.getY()
                            + ",'z':" + at.getZ() + ",'radius':4}", ""));
            p.getInventory().add(new ItemStack(Items.WATER_BUCKET));
            p.getInventory().add(new ItemStack(Items.LAVA_BUCKET));
            p.awardStat(net.minecraft.stats.Stats.JUMP, 3);
            PossessionTicker.tick(p.server);
            VisitTicker.check(p);
            h.assertTrue(service(h).progress(p.getUUID(), "gt_fluid").counter(0) == 1000, "un seau d'eau = 1000 mB");
            h.assertTrue(service(h).status(p.getUUID(), "gt_stat") == QuestStatus.COMPLETE, "statistique non lue");
            h.assertTrue(service(h).status(p.getUUID(), "gt_zone") == QuestStatus.COMPLETE, "zone non vue");
            h.assertTrue(service(h).status(p.getUUID(), "gt_far") == QuestStatus.AVAILABLE, "zone vue de trop loin");
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_choice")
    public static void choiceRewardAsksThenGivesThePickedLot(GameTestHelper h) {
        ChronicleTestData.install(Map.of("gt_lots", ChronicleTestData.table("gt_lots",
                "{'weight':1,'rewards':[{'type':'item','item':'minecraft:bread','count':1}]},"
                        + "{'weight':1,'rewards':[{'type':'item','item':'minecraft:apple','count':2}]}")),
                quest("gt_pick", "{'type':'command'}", "'rewards':[{'type':'choice','table':'gt_lots'}],"));
        ServerPlayer p = join(h, "ChPick");
        try {
            service(h).completeCommandObjective(p, "gt_pick", null);
            h.assertTrue(service(h).claimAll(p) == 0, "« tout réclamer » a choisi à la place du joueur");
            h.assertTrue(service(h).claim(p, "gt_pick") == ClaimResult.CHOICE_NEEDED, "réclamée sans choix");
            h.assertTrue(service(h).claim(p, "gt_pick", java.util.List.of(7)) == ClaimResult.CHOICE_NEEDED, "lot inexistant accepté");
            h.assertTrue(service(h).claim(p, "gt_pick", java.util.List.of(1)) == ClaimResult.OK, "choix refusé");
            h.assertTrue(p.getInventory().countItem(Items.APPLE) == 2 && p.getInventory().countItem(Items.BREAD) == 0, "mauvais lot");
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_locked_missing")
    public static void missingOrDraftDependencyKeepsTheQuestLocked(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_lost", BOX, after("gt_nulle_part")),
                quest("gt_draft", "{'type':'command'}", "'draft':true,"), quest("gt_next", BOX, after("gt_draft")));
        ServerPlayer p = join(h, "ChLost");
        try {
            h.assertTrue(service(h).status(p.getUUID(), "gt_lost") == QuestStatus.LOCKED, "dépendance absente ignorée");
            h.assertTrue(service(h).status(p.getUUID(), "gt_draft") == QuestStatus.HIDDEN, "brouillon visible");
            h.assertFalse(service(h).completeCommandObjective(p, "gt_draft", null), "brouillon avancé");
            h.assertTrue(service(h).status(p.getUUID(), "gt_next") == QuestStatus.LOCKED, "suite d'un brouillon ouverte");
            h.assertFalse(BookJson.forPlayer(p, ChronicleTestData.CHAPTER).toString().contains("gt_draft"), "brouillon dans le livre");
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_special")
    public static void namedItemsAreNotTakenWithoutAsking(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_give", "{'type':'item','item':'minecraft:iron_ingot','count':8,'consume':true}", ""));
        ServerPlayer p = join(h, "ChName");
        try {
            ItemStack named = new ItemStack(Items.IRON_INGOT, 8);
            named.setHoverName(net.minecraft.network.chat.Component.literal("Souvenir"));
            p.getInventory().add(named);
            p.getInventory().add(new ItemStack(Items.IRON_INGOT, 2));
            BookActions.deliver(p, "gt_give", 0);
            BookActions.deliver(p, "gt_give", 0);
            h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT) == 8, "objet nommé pris sans demander");
            BookActions.deliver(p, "gt_give", 0, true);
            h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT) == 2, "objet nommé refusé malgré l'accord");
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_leave_mail")
    public static void leavingATeamMailsUnclaimedRewardsOnce(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_left", "{'type':'command'}", COINS));
        ServerPlayer p = join(h, "ChLeft");
        UUID key = UUID.randomUUID();
        try {
            TeamResolvers.overrideForTest(team(key, p));
            service(h).completeCommandObjective(p, "gt_left", null);
            service(h).leaveTeam(p.getUUID(), key);
            TeamResolvers.overrideForTest(null);
            var mails = fr.eriniumgroup.skyzer.mail.MailService.get(p.server).inbox(p.getUUID());
            h.assertTrue(mails.size() == 1 && mails.get(0).cents() == 500, "courrier attendu : " + mails);
            h.assertTrue(service(h).unclaimedCount(p.getUUID()) == 0, "récompense encore réclamable");
        } finally {
            TeamResolvers.overrideForTest(null);
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_needs")
    public static void lockedQuestNamesWhatItNeeds(GameTestHelper h) {
        ChronicleTestData.install(quest("gt_a", BOX, ""), quest("gt_secret", BOX, after("gt_a") + "'hidden_until_unlocked':true,"),
                quest("gt_b", BOX, "'dependencies':{'mode':'count','count':2,'quests':['gt_a','gt_secret']},"));
        ServerPlayer p = join(h, "ChNeed");
        try {
            JsonObject b = quests(BookJson.forPlayer(p, ChronicleTestData.CHAPTER)).getAsJsonObject("gt_b");
            var needs = b.getAsJsonArray("needs");
            h.assertTrue(b.get("need").getAsInt() == 2 && needs.size() == 2, "nombre attendu : " + b);
            h.assertTrue(needs.get(0).getAsJsonObject().get("id").getAsString().equals("gt_a"), "quête connue non nommée");
            h.assertFalse(needs.get(1).getAsJsonObject().has("id"), "quête cachée dévoilée");
            BookActions.follow(p, "gt_b");
            h.assertTrue(service(h).followed(p.getUUID()) == null, "quête verrouillée suivie");
            BookActions.follow(p, "gt_a");
            h.assertTrue("gt_a".equals(service(h).followed(p.getUUID())), "quête non suivie");
        } finally {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }
}
