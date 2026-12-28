package fr.eriniumgroup.skyzer.gametest.codex;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.codex.CodexCollections;
import fr.eriniumgroup.skyzer.codex.CodexConfig;
import fr.eriniumgroup.skyzer.codex.CodexContent;
import fr.eriniumgroup.skyzer.codex.CodexItems;
import fr.eriniumgroup.skyzer.codex.CodexPlanItem;
import fr.eriniumgroup.skyzer.codex.CodexService;
import fr.eriniumgroup.skyzer.codex.ResonanceCompass;
import fr.eriniumgroup.skyzer.codex.ResonanceCompassItem;
import fr.eriniumgroup.skyzer.codex.ResonanceLocator;
import fr.eriniumgroup.skyzer.codex.CodexFragmentItem;
import fr.eriniumgroup.skyzer.codex.loot.CodexLootConfig;
import fr.eriniumgroup.skyzer.codex.loot.CodexLootRule;
import fr.eriniumgroup.skyzer.codex.reward.CodexFragmentReward;
import fr.eriniumgroup.skyzer.codex.web.CodexScreen;
import fr.eriniumgroup.skyzer.contracts.profile.TitleService;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.reward.RewardGranter;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import fr.eriniumgroup.skyzer.web.WebJsonMergePatch;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static fr.eriniumgroup.skyzer.gametest.codex.CodexTestSupport.check;
import static fr.eriniumgroup.skyzer.gametest.codex.CodexTestSupport.count;
import static fr.eriniumgroup.skyzer.gametest.codex.CodexTestSupport.hold;
import static fr.eriniumgroup.skyzer.gametest.codex.CodexTestSupport.received;
import static fr.eriniumgroup.skyzer.gametest.codex.CodexTestSupport.use;

/** Codex et Boussole de résonance (M9). Tout est synchrone ; l'état global est remis en fin d'essai. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CodexGameTests {

    private static final String EMPTY = "empty3x3x3";
    private static final String BATCH = "m9_codex";
    private static final String ID = CodexTestSupport.TEST_ID;

    private CodexGameTests() {}

    private static void with(GameTestHelper h, String name, Consumer<ServerPlayer> test) {
        CodexCollections.setForTest(Map.of(ID, CodexTestSupport.collection()));
        ResonanceLocator locator = ResonanceCompass.locator().orElse(null);
        ServerPlayer p = TestPlayers.join(h, name);
        try {
            CodexService.get(p.server).reset(p.getUUID(), null);
            p.getInventory().clearContent();
            test.accept(p);
        } finally {
            TestPlayers.leave(p);
            CodexLootConfig.setForTest(null);
            ResonanceCompass.setLocatorForTest(locator);
            CodexConfig.ENABLED.set(true);
            CodexCollections.reload();
        }
        h.succeed();
    }

    private static void read(ServerPlayer p, int index) {
        hold(p, CodexItems.fragment(ID, index));
        use(p);
    }

    private static long balance(ServerPlayer p) {
        return EconomyService.get(p.server).balance(p.getUUID());
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void readingRegistersOnceAndUsesTheFragment(GameTestHelper h) {
        with(h, "m9_lecture", p -> {
            ItemStack fragment = CodexItems.fragment(ID, 0);
            hold(p, fragment);
            CodexService service = CodexService.get(p.server);
            check(service.read(p, p.getMainHandItem()) == CodexService.ReadResult.NEW, "première lecture");
            check(p.getMainHandItem().isEmpty(), "le fragment lu est usé");
            hold(p, CodexItems.fragment(ID, 0));
            check(service.read(p, p.getMainHandItem()) == CodexService.ReadResult.ALREADY_READ, "relecture");
            check(p.getMainHandItem().getCount() == 1, "un double reste");
            check(service.readOf(p.getUUID()).equals(java.util.Set.of(ID + "#0")), "une seule inscription");
        });
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void threeSparesBuyAMissingFragment(GameTestHelper h) {
        with(h, "m9_doubles", p -> {
            CodexService service = CodexService.get(p.server);
            read(p, 0);
            p.getInventory().clearContent();
            p.getInventory().add(CodexItems.fragment(ID, 0));
            p.getInventory().add(CodexItems.fragment(ID, 0));
            check(!service.trade(p, ID), "deux doubles ne suffisent pas");
            p.getInventory().add(CodexItems.fragment(ID, 0));
            check(service.trade(p, ID), "échange refusé");
            List<ItemStack> bag = p.getInventory().items.stream().filter(s -> !s.isEmpty()).toList();
            check(bag.size() == 1 && bag.get(0).getCount() == 1, "un seul fragment reste : " + bag);
            check(CodexFragmentItem.ref(bag.get(0)).orElseThrow().index() != 0, "il devait manquer");
        });
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void forgedFragmentIsRefused(GameTestHelper h) {
        with(h, "m9_faux", p -> {
            CodexService service = CodexService.get(p.server);
            for (ItemStack forged : List.of(CodexItems.fragment("rien", 0), CodexItems.fragment(ID, 99),
                    CodexItems.fragment(ID, -1), new ItemStack(CodexContent.FRAGMENT.get()))) {
                check(service.read(p, forged) == CodexService.ReadResult.UNKNOWN, "fragment forgé accepté");
            }
            check(service.readOf(p.getUUID()).isEmpty(), "rien ne doit être inscrit");
        });
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void completingCollectionGrantsAllFour(GameTestHelper h) {
        with(h, "m9_complet", p -> {
            long before = balance(p);
            int xp = p.totalExperience;
            read(p, 0);
            read(p, 1);
            read(p, 2);
            check(balance(p) == before + 500, "Éclats");
            check(p.totalExperience == xp + 10, "XP");
            check(TitleService.get(p.server).unlocked(p.getUUID()).contains("allie_seve"), "titre");
            boolean plan = false;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                plan |= CodexPlanItem.result(p.getInventory().getItem(i)).is(Items.DIAMOND);
            }
            check(plan, "plan");
            check(CodexService.get(p.server).rewardedOf(p.getUUID()).contains(ID), "collection marquée");
        });
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void collectionRewardNeverTwice(GameTestHelper h) {
        with(h, "m9_double", p -> {
            read(p, 0);
            read(p, 1);
            read(p, 2);
            long after = balance(p);
            int plans = count(p, CodexContent.PLAN.get());
            read(p, 2);
            check(!CodexService.get(p.server).checkCollection(p, ID), "seconde récompense");
            check(balance(p) == after && count(p, CodexContent.PLAN.get()) == plans, "rien de plus");
        });
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void planGivesResult(GameTestHelper h) {
        with(h, "m9_plan", p -> {
            hold(p, CodexItems.plan(new ItemStack(Items.DIAMOND, 3)));
            use(p);
            check(count(p, Items.DIAMOND) == 3, "résultat du plan");
            check(count(p, CodexContent.PLAN.get()) == 0, "plan consommé");
        });
    }

    /** Par le vrai clic droit : le jeu vide la case du dernier plan après use(), le résultat doit survivre. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void lastPlanThroughRightClickKeepsResult(GameTestHelper h) {
        with(h, "m9_clic", p -> {
            hold(p, CodexItems.plan(new ItemStack(Items.DIAMOND, 3)));
            p.gameMode.useItem(p, p.serverLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
            check(count(p, Items.DIAMOND) == 3, "résultat du plan après clic droit");
            check(count(p, CodexContent.PLAN.get()) == 0, "plan consommé");
        });
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void codexFragmentRewardPrefersUnread(GameTestHelper h) {
        with(h, "m9_nonlu", p -> {
            read(p, 0);
            read(p, 1);
            p.getInventory().clearContent();
            RewardGranter.grant(p, List.of(new CodexFragmentReward(ID, Optional.empty())), "essai");
            boolean found = false;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                ItemStack s = p.getInventory().getItem(i);
                found |= s.is(CodexContent.FRAGMENT.get()) && s.getOrCreateTag().getInt("Index") == 2;
            }
            check(found, "le fragment non lu doit être donné");
        });
    }

    private static List<ItemStack> chest(ServerPlayer p, boolean withPlayer) {
        ServerLevel level = p.serverLevel();
        LootParams.Builder params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, p.position());
        if (withPlayer) {
            params.withParameter(LootContextParams.THIS_ENTITY, p);
        }
        return level.getServer().getLootData().getLootTable(BuiltInLootTables.SIMPLE_DUNGEON)
                .getRandomItems(params.create(LootContextParamSets.CHEST));
    }

    private static boolean hasFragment(List<ItemStack> loot) {
        return loot.stream().anyMatch(s -> s.is(CodexContent.FRAGMENT.get()));
    }

    private static void alwaysDrop() {
        CodexLootConfig.setForTest(List.of(new CodexLootRule(List.of("minecraft:**"), List.of(), true, 1.0,
                Map.of(ID, 1))));
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void fragmentInChestTable(GameTestHelper h) {
        with(h, "m9_coffre", p -> {
            alwaysDrop();
            check(hasFragment(chest(p, true)), "fragment attendu dans le coffre");
        });
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void fragmentWithoutPlayerContext(GameTestHelper h) {
        with(h, "m9_sansjoueur", p -> {
            alwaysDrop();
            check(hasFragment(chest(p, false)), "fragment attendu sans joueur");
        });
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void noFragmentInBlockLoot(GameTestHelper h) {
        with(h, "m9_bloc", p -> {
            alwaysDrop();
            LootParams.Builder params = new LootParams.Builder(p.serverLevel())
                    .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(p.blockPosition()))
                    .withParameter(LootContextParams.TOOL, new ItemStack(Items.DIAMOND_PICKAXE));
            check(!hasFragment(Blocks.STONE.defaultBlockState().getDrops(params)), "pas de fragment dans un bloc");
        });
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void compassWithoutLocatorIsSilent(GameTestHelper h) {
        with(h, "m9_muette", p -> {
            ResonanceCompass.setLocatorForTest(null);
            hold(p, new ItemStack(CodexContent.RESONANCE_COMPASS.get()));
            received(p, "");
            use(p);
            check(received(p, "skyzer_beyond.codex.compass.silent") == 1, "message de silence");
            check(ResonanceCompassItem.target(p.getMainHandItem()) == null, "aucune cible");
        });
    }

    private static ResonanceLocator locator(AtomicReference<String> filter, @Nullable GlobalPos target) {
        return new ResonanceLocator() {
            @Override
            public void locate(ServerPlayer player, ItemStack compass, String f, Consumer<Optional<GlobalPos>> then) {
                filter.set(f);
                then.accept(Optional.ofNullable(target));
            }

            @Override
            public List<String> filters() {
                return List.of("all", "seve");
            }
        };
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void compassStoresTarget(GameTestHelper h) {
        with(h, "m9_cible", p -> {
            GlobalPos target = GlobalPos.of(p.level().dimension(), new BlockPos(1000, 60, 1000));
            ResonanceCompass.setLocatorForTest(locator(new AtomicReference<>(), target));
            hold(p, new ItemStack(CodexContent.RESONANCE_COMPASS.get()));
            use(p);
            check(target.equals(ResonanceCompassItem.target(p.getMainHandItem())), "cible gardée");
            check(p.getCooldowns().isOnCooldown(CodexContent.RESONANCE_COMPASS.get()), "refroidissement");
        });
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void sneakUseGoesToLocator(GameTestHelper h) {
        with(h, "m9_filtre", p -> {
            AtomicReference<String> filter = new AtomicReference<>();
            ResonanceCompass.setLocatorForTest(locator(filter, null));
            hold(p, new ItemStack(CodexContent.RESONANCE_COMPASS.get()));
            p.setShiftKeyDown(true);
            use(p);
            p.setShiftKeyDown(false);
            use(p);
            check("seve".equals(filter.get()), "filtre transmis : " + filter.get());
        });
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void disabledCodexIsInert(GameTestHelper h) {
        with(h, "m9_coupe", p -> {
            alwaysDrop();
            CodexConfig.ENABLED.set(false);
            check(!hasFragment(chest(p, true)), "aucun fragment désactivé");
            read(p, 0);
            CodexService service = CodexService.get(p.server);
            check(service.readOf(p.getUUID()).isEmpty() && p.getMainHandItem().getCount() == 1, "lecture refusée");
            TestPlayers.op(p);
            try {
                p.server.getCommands().getDispatcher().execute("skz codex give " + p.getGameProfile().getName() + " " + ID,
                        p.createCommandSourceStack());
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                throw new IllegalStateException(e);
            }
            check(count(p, CodexContent.FRAGMENT.get()) == 1, "give refusé : seul le fragment tenu reste");
            CodexScreen.open(p);
            check(WebSessions.current(p).filter("codex"::equals).isEmpty(), "pas d'écran");
            CodexConfig.ENABLED.set(true);
            use(p);
            check(service.readOf(p.getUUID()).contains(ID + "#0"), "réactivé : lecture inscrite");
        });
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void codexStateHidesUnreadText(GameTestHelper h) {
        with(h, "m9_secret", p -> {
            read(p, 0);
            read(p, 2);
            JsonObject state = CodexScreen.state(p, null);
            JsonObject unread = state.getAsJsonObject("fragments").getAsJsonObject("1");
            check(!unread.has("text") && !unread.has("title"), "texte non lu envoyé");
            check(!state.has("lorePages"), "lore envoyé avant la fin");
        });
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void codexReadIsPatched(GameTestHelper h) {
        with(h, "m9_patch", p -> {
            JsonObject before = CodexScreen.state(p, null);
            read(p, 1);
            JsonObject patch = CodexScreen.patchFor(p, ID + "#1");
            check(patch.getAsJsonObject("fragments").keySet().equals(java.util.Set.of("1")), "seule l'entrée lue");
            JsonElement merged = WebJsonMergePatch.apply(before, patch);
            check(merged.equals(CodexScreen.state(p, null)), "fusion différente de l'état complet");
        });
    }
}
