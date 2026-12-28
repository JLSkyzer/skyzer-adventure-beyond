package fr.eriniumgroup.skyzer.gametest.contracts;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import fr.eriniumgroup.skyzer.contracts.ContractService;
import fr.eriniumgroup.skyzer.contracts.ContractsConfig;
import fr.eriniumgroup.skyzer.contracts.RerollResult;
import fr.eriniumgroup.skyzer.contracts.block.ContractsContent;
import fr.eriniumgroup.skyzer.contracts.block.PlaqueOrder;
import fr.eriniumgroup.skyzer.contracts.block.OrderPlaqueBlock;
import fr.eriniumgroup.skyzer.contracts.category.ContractCategories;
import fr.eriniumgroup.skyzer.contracts.category.ContractCategory;
import fr.eriniumgroup.skyzer.contracts.category.DrawContext;
import fr.eriniumgroup.skyzer.contracts.collect.ContractPoolCache;
import fr.eriniumgroup.skyzer.contracts.gen.ContractPools;
import fr.eriniumgroup.skyzer.contracts.gen.PoolReport;
import fr.eriniumgroup.skyzer.contracts.gen.PoolTarget;
import fr.eriniumgroup.skyzer.contracts.model.*;
import fr.eriniumgroup.skyzer.contracts.profile.AvatarJson;
import fr.eriniumgroup.skyzer.contracts.profile.CosmeticService;
import fr.eriniumgroup.skyzer.contracts.profile.TitleService;
import fr.eriniumgroup.skyzer.contracts.web.ContractsViews;
import fr.eriniumgroup.skyzer.core.progress.ReputationService;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import fr.eriniumgroup.skyzer.spawn.board.LeaderboardEntry;
import fr.eriniumgroup.skyzer.spawn.board.Leaderboards;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebSessions;
import fr.eriniumgroup.skyzer.web.packet.C2SWebAction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.*;
import java.util.function.Consumer;

/**
 * Contrats des joueurs (M8). Tout est synchrone : les pools d'essai sont posés au début et retirés à la fin de
 * chaque essai, sans jamais construire ceux du monde.
 */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ContractsGameTests {

    private static final String EMPTY = "empty3x3x3";
    private static final String[] ITEMS = {"minecraft:iron_ingot", "minecraft:cobblestone", "minecraft:oak_log",
            "minecraft:wheat", "minecraft:coal", "minecraft:stick", "minecraft:sand", "minecraft:clay_ball",
            "minecraft:flint", "minecraft:string"};

    private static boolean extraUnlocked;
    private static boolean extraRegistered;

    private ContractsGameTests() {}

    // --- outillage -------------------------------------------------------------------------------------------

    private static PoolTarget item(String id, int act) {
        return new PoolTarget(TargetKind.ITEM, id, act, Difficulty.EASY, 1, false, "minecraft");
    }

    public static ContractPools itemPools() {
        List<PoolTarget> items = Arrays.stream(ITEMS).map(i -> item(i, 1)).toList();
        Map<SkyzerOrder, List<PoolTarget>> byOrder = new EnumMap<>(SkyzerOrder.class);
        for (SkyzerOrder o : SkyzerOrder.values()) {
            byOrder.put(o, items);
        }
        return new ContractPools(items, List.of(), List.of(), List.of(), List.of(), List.of(), byOrder,
                new PoolReport(Map.of(), List.of(), List.of()), 1, 0);
    }

    private static ContractDraft draft(SkyzerOrder order, ContractType type, TargetKind kind, String target,
                                       long required) {
        return new ContractDraft(order, ContractPeriod.DAILY, type, kind, target, required, Difficulty.EASY, false, 1);
    }

    /** Joueur neuf, pools posés ; tout est remis en l'état même si l'essai échoue. */
    private static void with(GameTestHelper h, String name, ContractPools pools, Consumer<ServerPlayer> body) {
        ContractPoolCache.setForTest(ContractPools.EMPTY);
        ServerPlayer p = TestPlayers.join(h, name);
        try {
            ContractService.get(p.server).forgetForTest(p.getUUID());
            ContractPoolCache.setForTest(pools);
            body.accept(p);
        } finally {
            ContractService.get(p.server).forgetForTest(p.getUUID());
            ContractService.setClockForTest(null);
            ContractPoolCache.clear();
            TestPlayers.leave(p);
        }
        h.succeed();
    }

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new net.minecraft.gametest.framework.GameTestAssertException(message);
        }
    }

    private static List<Contract> mine(ServerPlayer p) {
        return ContractService.get(p.server).listOf(p.getUUID());
    }

    private static void pickup(ServerPlayer p, ItemEntity entity) {
        MinecraftForge.EVENT_BUS.post(new PlayerEvent.ItemPickupEvent(p, entity, entity.getItem().copy()));
    }

    private static ItemEntity entity(ServerPlayer p, ItemStack stack) {
        return new ItemEntity(p.serverLevel(), p.getX(), p.getY(), p.getZ(), stack);
    }

    private static int count(ServerPlayer p, net.minecraft.world.item.Item item) {
        return p.getInventory().countItem(item);
    }

    // --- essais ----------------------------------------------------------------------------------------------

    @GameTest(template = EMPTY, batch = "ctr_disabled")
    public static void disabledContractsAreInert(GameTestHelper h) {
        with(h, "CtrOff", itemPools(), p -> {
            boolean before = ContractsConfig.ENABLED.get();
            ContractsConfig.ENABLED.set(false);
            try {
                ContractService s = ContractService.get(p.server);
                check(s.contractsOf(p).isEmpty() && mine(p).isEmpty(), "aucun contrat quand c'est désactivé");
                s.addProgress(p, ContractType.HARVEST, TargetKind.ITEM, ITEMS[0], 5);
                check(s.reroll(p, UUID.randomUUID()) == RerollResult.UNKNOWN, "reroll refusé");
                check(s.summary(p.getUUID()).equals(new ContractSummary(0, 0, 0)), "résumé vide");
                fr.eriniumgroup.skyzer.contracts.web.ContractsScreen.open(p, null);
                check(!WebSessions.current(p).equals(Optional.of("contracts")), "aucun écran ouvert");
            } finally {
                ContractsConfig.ENABLED.set(before);
            }
            check(ContractService.get(p.server).contractsOf(p).size() == 6, "six contrats une fois réactivé");
        });
    }

    @GameTest(template = EMPTY, batch = "ctr_six")
    public static void threeDailyAndThreeWeeklyOnePerOrder(GameTestHelper h) {
        with(h, "CtrSix", itemPools(), p -> {
            List<Contract> list = ContractService.get(p.server).contractsOf(p);
            for (ContractPeriod period : ContractPeriod.values()) {
                List<Contract> of = list.stream().filter(c -> c.period == period).toList();
                check(of.size() == 3, "trois contrats " + period);
                check(of.stream().map(c -> c.order).distinct().count() == 3, "un par Ordre");
                check(of.stream().map(c -> c.target).distinct().count() == 3, "cibles distinctes");
            }
            check(ContractService.get(p.server).contractsOf(p).equals(list), "rien n'est retiré au second appel");
        });
    }

    @GameTest(template = EMPTY, batch = "ctr_downtime")
    public static void downtimeAcrossBoundaryDrawsOnce(GameTestHelper h) {
        with(h, "CtrDown", itemPools(), p -> {
            ContractService s = ContractService.get(p.server);
            ContractService.setClockForTest(Clock.fixed(Instant.parse("2026-12-09T12:00:00Z"), ZoneOffset.UTC));
            Set<UUID> first = new HashSet<>();
            s.contractsOf(p).forEach(c -> first.add(c.id));
            // trois semaines d'arrêt : un seul renouvellement
            ContractService.setClockForTest(Clock.fixed(Instant.parse("2026-12-30T12:00:00Z"), ZoneOffset.UTC));
            List<Contract> after = s.contractsOf(p);
            check(after.size() == 6 && after.stream().noneMatch(c -> first.contains(c.id)), "six nouveaux contrats");
            // horloge reculée : rien n'est redistribué
            ContractService.setClockForTest(Clock.fixed(Instant.parse("2026-12-09T12:00:00Z"), ZoneOffset.UTC));
            check(s.contractsOf(p).equals(after), "une horloge reculée ne redistribue rien");
        });
    }

    /** Un mob tué par {@code killer} laisse tomber {@code stack}. */
    private static void kill(ServerPlayer killer, LivingEntity victim, ItemStack stack) {
        MinecraftForge.EVENT_BUS.post(new LivingDropsEvent(victim, killer.damageSources().playerAttack(killer),
                new ArrayList<>(List.of(entity(killer, stack))), 0, true));
    }

    private static Zombie zombie(ServerPlayer p) {
        return EntityType.ZOMBIE.create(p.serverLevel());
    }

    @GameTest(template = EMPTY, batch = "ctr_harvest")
    public static void harvestCountsDropsFishingCraftSmelt(GameTestHelper h) {
        with(h, "CtrHarv", ContractPools.EMPTY, p -> {
            ContractService s = ContractService.get(p.server);
            Contract c = s.addForTest(p, draft(SkyzerOrder.SEVE, ContractType.HARVEST, TargetKind.ITEM,
                    "minecraft:iron_ingot", 10), 100);
            kill(p, zombie(p), new ItemStack(Items.IRON_INGOT, 3));
            FishingHook hook = new FishingHook(p, p.serverLevel(), 0, 0);
            MinecraftForge.EVENT_BUS.post(new ItemFishedEvent(List.of(new ItemStack(Items.IRON_INGOT, 2)), 1, hook));
            hook.discard();
            MinecraftForge.EVENT_BUS.post(new PlayerEvent.ItemCraftedEvent(p, new ItemStack(Items.IRON_INGOT, 2),
                    p.getInventory()));
            MinecraftForge.EVENT_BUS.post(new PlayerEvent.ItemSmeltedEvent(p, new ItemStack(Items.IRON_INGOT, 1)));
            check(c.progress == 8 && !c.completed, "progression 8, lue " + c.progress);
            long before = EconomyService.get(p.server).balance(p.getUUID());
            kill(p, zombie(p), new ItemStack(Items.IRON_INGOT, 64));
            long paid = EconomyService.get(p.server).balance(p.getUUID()) - before;
            check(c.completed && c.progress == 10 && paid > 0, "rempli et payé");
            kill(p, zombie(p), new ItemStack(Items.IRON_INGOT, 64));
            check(EconomyService.get(p.server).balance(p.getUUID()) - before == paid, "jamais payé deux fois");
        });
    }

    @GameTest(template = EMPTY, batch = "ctr_toss")
    public static void recoveredItemsDoNotCountAsHarvest(GameTestHelper h) {
        with(h, "CtrToss", ContractPools.EMPTY, p -> {
            Contract c = ContractService.get(p.server).addForTest(p, draft(SkyzerOrder.SEVE, ContractType.HARVEST,
                    TargetKind.ITEM, "minecraft:iron_ingot", 10), 100);
            // bloc cassé, conteneur, distributeur, pile fusionnée : tout cela ne fait qu'un ramassage
            pickup(p, entity(p, new ItemStack(Items.IRON_INGOT, 5)));
            Zombie holder = zombie(p);
            holder.setPersistenceRequired();
            kill(p, holder, new ItemStack(Items.IRON_INGOT, 5));
            kill(p, p, new ItemStack(Items.IRON_INGOT, 5));
            check(c.progress == 0, "rien de compté, lu " + c.progress);
        });
    }

    @GameTest(template = EMPTY, batch = "ctr_dead")
    public static void deadPlayerDoesNotProgress(GameTestHelper h) {
        with(h, "CtrDead", ContractPools.EMPTY, p -> {
            ContractService s = ContractService.get(p.server);
            Contract c = s.addForTest(p, draft(SkyzerOrder.ETOILES, ContractType.HUNT, TargetKind.ENTITY,
                    "minecraft:zombie", 1), 100);
            float health = p.getHealth();
            p.setHealth(0);
            s.addProgress(p, ContractType.HUNT, TargetKind.ENTITY, "minecraft:zombie", 1);
            p.setHealth(health);
            check(c.progress == 0 && !c.completed, "un mort ne remplit rien");
        });
    }

    @GameTest(template = EMPTY, batch = "ctr_data")
    public static void deliverNeverTakesStacksWithData(GameTestHelper h) {
        with(h, "CtrData", ContractPools.EMPTY, p -> {
            ContractService s = ContractService.get(p.server);
            p.getInventory().clearContent();
            p.getInventory().setItem(0, EnchantedBookItem.createForEnchantment(
                    new EnchantmentInstance(Enchantments.MENDING, 1)));
            p.getInventory().setItem(1, PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.STRENGTH));
            ItemStack cell = new ItemStack(Items.IRON_INGOT);
            cell.getOrCreateTag().putInt("Energy", 1000);
            p.getInventory().setItem(2, cell);
            for (String id : List.of("minecraft:enchanted_book", "minecraft:potion", "minecraft:iron_ingot")) {
                Contract c = s.addForTest(p, draft(SkyzerOrder.ENGRENAGE, ContractType.DELIVERY, TargetKind.ITEM,
                        id, 5), 100);
                check(s.deliver(p, c.id) == 0, "objet porteur de données pris : " + id);
            }
            // la fiole d'eau telle qu'elle sort du jeu, et un simple coût de réparation, ne valent rien de plus
            p.getInventory().setItem(3, PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER));
            ItemStack repaired = new ItemStack(Items.IRON_PICKAXE);
            repaired.setRepairCost(1);
            p.getInventory().setItem(4, repaired);
            for (String id : List.of("minecraft:potion", "minecraft:iron_pickaxe")) {
                Contract c = s.addForTest(p, draft(SkyzerOrder.SEVE, ContractType.DELIVERY, TargetKind.ITEM,
                        id, 1), 101);
                check(s.deliver(p, c.id) == 1, "objet neuf refusé : " + id);
            }
        });
    }

    @GameTest(template = EMPTY, batch = "ctr_deliver")
    public static void deliverConsumesOnlyNeeded(GameTestHelper h) {
        with(h, "CtrDeliv", ContractPools.EMPTY, p -> {
            ContractService s = ContractService.get(p.server);
            Contract c = s.addForTest(p, draft(SkyzerOrder.ENGRENAGE, ContractType.DELIVERY, TargetKind.ITEM,
                    "minecraft:iron_ingot", 10), 100);
            ItemStack named = new ItemStack(Items.IRON_INGOT, 4);
            named.setHoverName(Component.literal("à garder"));
            p.getInventory().clearContent();
            p.getInventory().setItem(0, named);
            p.getInventory().setItem(1, new ItemStack(Items.IRON_INGOT, 6));
            p.getInventory().setItem(2, new ItemStack(Items.IRON_INGOT, 9));
            check(s.deliver(p, c.id) == 10 && c.completed, "dix livrés");
            check(count(p, Items.IRON_INGOT) == 9, "reste 5 + 4 renommés, lu " + count(p, Items.IRON_INGOT));
            check(s.deliver(p, c.id) == 0 && count(p, Items.IRON_INGOT) == 9, "rien de plus après la fin");
            check(s.reroll(p, c.id) == RerollResult.COMPLETED, "pas de reroll d'un contrat rempli");
        });
    }

    @GameTest(template = EMPTY, batch = "ctr_fake")
    public static void huntIgnoresFakePlayer(GameTestHelper h) {
        with(h, "CtrHunt", ContractPools.EMPTY, p -> {
            Contract c = ContractService.get(p.server).addForTest(p, draft(SkyzerOrder.ETOILES, ContractType.HUNT,
                    TargetKind.ENTITY, "minecraft:zombie", 3), 100);
            FakePlayer fake = FakePlayerFactory.getMinecraft(p.serverLevel());
            for (ServerPlayer killer : List.of(fake, p)) {
                Zombie z = EntityType.ZOMBIE.create(p.serverLevel());
                z.moveTo(p.getX(), p.getY(), p.getZ(), 0, 0);
                p.serverLevel().addFreshEntity(z);
                z.hurt(p.serverLevel().damageSources().playerAttack(killer), 1000);
                z.discard();
            }
            check(c.progress == 1, "seul le vrai joueur compte, lu " + c.progress);
        });
    }

    @GameTest(template = EMPTY, batch = "ctr_act")
    public static void actLimitsTargets(GameTestHelper h) {
        PoolTarget late = item("minecraft:diamond", 3);
        Map<SkyzerOrder, List<PoolTarget>> byOrder = new EnumMap<>(SkyzerOrder.class);
        for (SkyzerOrder o : SkyzerOrder.values()) {
            byOrder.put(o, List.of(late));
        }
        ContractPools pools = new ContractPools(List.of(late), List.of(), List.of(), List.of(), List.of(), List.of(),
                byOrder, new PoolReport(Map.of(), List.of(), List.of()), 1, 0);
        with(h, "CtrAct", pools, p -> check(ContractService.get(p.server).contractsOf(p).isEmpty(),
                "une cible d'Acte 3 n'est pas proposée à l'Acte 1"));
    }

    @GameTest(template = EMPTY, batch = "ctr_summary")
    public static void summaryCountsActiveWithoutDrawing(GameTestHelper h) {
        with(h, "CtrSum", itemPools(), p -> {
            ContractService s = ContractService.get(p.server);
            s.forgetForTest(p.getUUID());
            check(s.summary(p.getUUID()).equals(new ContractSummary(0, 0, 0)) && mine(p).isEmpty(),
                    "la lecture ne tire rien");
            s.contractsOf(p);
            check(s.summary(p.getUUID()).equals(new ContractSummary(6, 0, 0)), "six en cours");
        });
    }

    @GameTest(template = EMPTY, batch = "ctr_reroll")
    public static void rerollRules(GameTestHelper h) {
        with(h, "CtrRer", itemPools(), p -> {
            ContractService s = ContractService.get(p.server);
            EconomyService economy = EconomyService.get(p.server);
            ContractService.setClockForTest(Clock.fixed(Instant.parse("2026-12-09T12:00:00Z"), ZoneOffset.UTC));
            long balance = economy.balance(p.getUUID());
            if (balance > 0) {
                economy.destroy(p.getUUID(), balance, TxType.ADMIN, "test");
            }
            UUID first = s.contractsOf(p).get(0).id;
            check(s.reroll(p, first) == RerollResult.OK_FREE, "premier reroll gratuit");
            check(s.reroll(p, first) == RerollResult.UNKNOWN, "un contrat échangé n'existe plus");
            UUID second = mine(p).get(0).id;
            check(s.reroll(p, second) == RerollResult.INSUFFICIENT_FUNDS, "solde insuffisant");
            check(mine(p).get(0).id.equals(second), "contrat inchangé");
            long price = s.nextRerollPrice(p.getUUID());
            economy.credit(p.getUUID(), price * 2, TxType.ADMIN, "test");
            check(s.reroll(p, second) == RerollResult.OK_PAID, "reroll payant");
            check(economy.balance(p.getUUID()) == price, "une seule fois le prix détruit");
            check(mine(p).size() == 6, "toujours six contrats");
            ContractService.setClockForTest(Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC));
            check(s.nextRerollPrice(p.getUUID()) == 0, "gratuit le lendemain");
        });
    }

    @GameTest(template = EMPTY, batch = "ctr_reputation")
    public static void reputationUnlocksTitleAndCosmetic(GameTestHelper h) {
        with(h, "CtrRep", ContractPools.EMPTY, p -> {
            ReputationService.get(p.server).add(p.getUUID(), SkyzerOrder.SEVE, 2000, "test");
            check(ReputationService.get(p.server).tier(p.getUUID(), SkyzerOrder.SEVE) == 4, "palier 4");
            Set<String> titles = TitleService.get(p.server).unlocked(p.getUUID());
            check(titles.contains("allie_seve") && titles.contains("gardien_seve"), "titres " + titles);
            check(CosmeticService.get(p.server).unlocked(p.getUUID()).contains("particles_seve"), "particules");
        });
    }

    /** Une pile de 10 vidée en deux fois : 4, puis 6, jamais 10 de plus. */
    @GameTest(template = EMPTY, batch = "ctr_furnace")
    public static void furnaceCountsOnlyWhatLeaves(GameTestHelper h) {
        with(h, "CtrFou", ContractPools.EMPTY, p -> {
            ContractService s = ContractService.get(p.server);
            Contract c = s.addForTest(p, draft(SkyzerOrder.ENGRENAGE, ContractType.HARVEST, TargetKind.ITEM,
                    "minecraft:iron_ingot", 100), 100);
            net.minecraft.world.SimpleContainer furnace = new net.minecraft.world.SimpleContainer(1);
            furnace.setItem(0, new ItemStack(Items.IRON_INGOT, 10));
            var slot = new net.minecraft.world.inventory.FurnaceResultSlot(p, furnace, 0, 0, 0);
            for (int n : new int[]{4, 6}) {
                slot.onTake(p, slot.remove(n));
            }
            check(c.progress == 10, "compté " + c.progress);
        });
    }

    @GameTest(template = EMPTY, batch = "ctr_staff")
    public static void staffReplacesAndGivesBack(GameTestHelper h) {
        with(h, "CtrStf", itemPools(), p -> {
            ContractService s = ContractService.get(p.server);
            Contract old = s.contractsOf(p).stream().filter(c -> c.type == ContractType.DELIVERY).findFirst().orElse(null);
            if (old != null) {
                old.progress = 2;
                String target = old.target;
                check(s.replaceForStaff(p, old.id), "remplacement refusé");
                int back = p.getInventory().items.stream().filter(x -> !x.isEmpty()
                        && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(x.getItem()).toString().equals(target))
                        .mapToInt(ItemStack::getCount).sum();
                check(back == 2, "rendu " + back);
                check(s.contractsOf(p).stream().noneMatch(c -> c.id.equals(old.id)), "l'ancien contrat est resté");
            }
            Set<UUID> before = new HashSet<>();
            s.contractsOf(p).forEach(c -> before.add(c.id));
            s.resetForStaff(p);
            check(s.contractsOf(p).size() == 6 && s.contractsOf(p).stream().noneMatch(c -> before.contains(c.id)), "remise à zéro");
        });
    }

    @GameTest(template = EMPTY, batch = "ctr_title")
    public static void titleShownInDisplayName(GameTestHelper h) {
        with(h, "CtrTit", ContractPools.EMPTY, p -> {
            TitleService titles = TitleService.get(p.server);
            check(!titles.setActive(p, "allie_seve") || titles.unlocked(p.getUUID()).contains("allie_seve"),
                    "un titre non débloqué est refusé");
            titles.unlock(p.getUUID(), "allie_seve");
            check(titles.setActive(p, "allie_seve"), "titre activé");
            check(p.getDisplayName().getString().startsWith("["), "préfixe : " + p.getDisplayName().getString());
            check(titles.setActive(p, null) && !p.getDisplayName().getString().startsWith("["), "préfixe retiré");
        });
    }

    @GameTest(template = EMPTY, batch = "ctr_section")
    public static void titleStripsSectionSign(GameTestHelper h) {
        String shown = LocalizedText.literal("§kTitre", "§kTitle").toComponent("fr_fr").getString();
        if (shown.contains("§")) {
            h.fail("code de formatage non retiré : " + shown);
            return;
        }
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = "ctr_cosmetic")
    public static void activeCosmeticMustBeUnlocked(GameTestHelper h) {
        with(h, "CtrCos", ContractPools.EMPTY, p -> {
            CosmeticService c = CosmeticService.get(p.server);
            if (!c.unlocked(p.getUUID()).contains("particles_seve")) {
                check(!c.setActiveParticle(p.getUUID(), "particles_seve"), "refusé sans déblocage");
                c.unlock(p.getUUID(), "particles_seve");
            }
            check(c.setActiveParticle(p.getUUID(), "particles_seve"), "accepté après déblocage");
            check(!c.setActiveFrame(p.getUUID(), "particles_seve"), "des particules ne sont pas un cadre");
            c.setActiveParticle(p.getUUID(), null);
        });
    }

    @GameTest(template = EMPTY, batch = "ctr_avatar")
    public static void avatarJsonCarriesFrame(GameTestHelper h) {
        with(h, "CtrAva", ContractPools.EMPTY, p -> {
            CosmeticService c = CosmeticService.get(p.server);
            c.setActiveFrame(p.getUUID(), null);
            JsonObject none = AvatarJson.of(p.server, p.getUUID());
            check("none".equals(none.get("frame").getAsString()), "sans cadre");
            check(none.get("uuid").getAsString().matches("[0-9a-f]{32}"), "uuid en 32 chiffres");
            c.unlock(p.getUUID(), "frame_seve");
            check(c.setActiveFrame(p.getUUID(), "frame_seve"), "cadre activé");
            check("seve".equals(AvatarJson.of(p.server, p.getUUID()).get("frame").getAsString()), "cadre seve");
            c.setActiveFrame(p.getUUID(), null);
        });
    }

    @GameTest(template = EMPTY, batch = "ctr_boards")
    public static void leaderboardsCountCompletions(GameTestHelper h) {
        with(h, "CtrTop", ContractPools.EMPTY, p -> {
            ContractService s = ContractService.get(p.server);
            for (int i = 0; i < 2; i++) {
                s.addForTest(p, draft(SkyzerOrder.SEVE, ContractType.HUNT, TargetKind.ENTITY, "minecraft:pig", 1),
                        100 + i);
            }
            s.addProgress(p, ContractType.HUNT, TargetKind.ENTITY, "minecraft:pig", 1);
            check(value(p, "contracts_week") == 2 && value(p, "contracts_total") == 2, "deux contrats comptés");
            ContractService.setClockForTest(Clock.fixed(Instant.now().plusSeconds(8 * 86_400L), ZoneOffset.UTC));
            check(value(p, "contracts_week") == 0 && value(p, "contracts_total") == 2, "semaine suivante");
        });
    }

    private static long value(ServerPlayer p, String board) {
        return Leaderboards.topVisible(p.server, board, 100, id -> false).stream()
                .filter(e -> e.player().equals(p.getUUID())).mapToLong(LeaderboardEntry::value).findFirst().orElse(0);
    }

    @GameTest(template = EMPTY, batch = "ctr_category")
    public static void extraCategoryAddsContractsWhenUnlocked(GameTestHelper h) {
        if (!extraRegistered) {
            ContractCategories.register(new ContractCategory() {
                @Override
                public String id() {
                    return "test_extra";
                }

                @Override
                public boolean unlocked(ServerPlayer player) {
                    return extraUnlocked;
                }

                @Override
                public int count(ContractPeriod period) {
                    return period == ContractPeriod.DAILY ? 2 : 0;
                }

                @Override
                public Optional<ContractDraft> draw(DrawContext c) {
                    return c.pools().items().stream().filter(t -> !c.excludeTargets().contains(t.id())).findFirst()
                            .map(t -> new ContractDraft(c.order(), c.period(), ContractType.HARVEST, t.kind(), t.id(),
                                    1, t.difficulty(), false, t.act()));
                }

                @Override
                public LocalizedText title() {
                    return LocalizedText.literal("Essai", "Test");
                }
            });
            extraRegistered = true;
        }
        with(h, "CtrCat", itemPools(), p -> {
            ContractService s = ContractService.get(p.server);
            check(s.contractsOf(p).size() == 6, "six sans la catégorie");
            extraUnlocked = true;
            try {
                check(s.contractsOf(p).size() == 8, "huit avec elle");
            } finally {
                extraUnlocked = false;
            }
        });
    }

    @GameTest(template = EMPTY, batch = "ctr_screen")
    public static void contractsScreenStateHasSixAndPrices(GameTestHelper h) {
        with(h, "CtrScr", itemPools(), p -> {
            ContractService.get(p.server).contractsOf(p);
            JsonObject state = ContractsViews.contracts(p);
            check(state.getAsJsonObject("contracts").size() == 6 && state.getAsJsonArray("order").size() == 6, "six");
            check(state.getAsJsonObject("reroll").get("price").getAsLong() == 0, "premier reroll gratuit");
            check(state.getAsJsonObject("orders").size() == 3, "trois Ordres");
        });
    }

    @GameTest(template = EMPTY, batch = "ctr_plaque")
    public static void plaqueShowsOrderReputation(GameTestHelper h) {
        with(h, "CtrPla", itemPools(), p -> {
            ContractService s = ContractService.get(p.server);
            s.contractsOf(p);
            ReputationService reputation = ReputationService.get(p.server);
            long now = reputation.get(p.getUUID(), SkyzerOrder.ENGRENAGE);
            reputation.add(p.getUUID(), SkyzerOrder.ENGRENAGE, 600 - now, "test");
            JsonObject state = ContractsViews.plaqueState(p, SkyzerOrder.ENGRENAGE);
            JsonObject order = state.getAsJsonObject("orders").getAsJsonObject("engrenage");
            check(order.get("reputation").getAsLong() == 600 && order.get("next").getAsLong() == 1100, "paliers");
            check(state.getAsJsonObject("contracts").size() == 2, "les contrats de l'Ordre seulement");
        });
    }

    @GameTest(template = EMPTY, batch = "ctr_security")
    public static void plaqueActionsOnlyTouchItsOrder(GameTestHelper h) {
        with(h, "CtrSec", ContractPools.EMPTY, p -> {
            ContractService s = ContractService.get(p.server);
            Contract other = s.addForTest(p, draft(SkyzerOrder.SEVE, ContractType.DELIVERY, TargetKind.ITEM,
                    "minecraft:iron_ingot", 5), 100);
            BlockPos pos = h.absolutePos(new BlockPos(1, 2, 2));
            h.getLevel().setBlock(pos, ContractsContent.PLAQUE_ORDRE.get().defaultBlockState()
                    .setValue(OrderPlaqueBlock.ORDER, PlaqueOrder.ETOILES), 2);
            p.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 5));
            String payload = "{\"contract\":\"" + other.id + "\"}";
            WebSessions.open(p, "plaque_ordre", pos);
            WebActionRouter.dispatch(p, new C2SWebAction("plaque_ordre", "deliver", payload));
            check(other.progress == 0, "la plaque d'un autre Ordre ne livre rien");
            // un écran jamais ouvert : l'action est refusée par le routeur
            WebSessions.open(p, "plaque_ordre", pos);
            WebActionRouter.dispatch(p, new C2SWebAction("contracts", "deliver", payload));
            check(other.progress == 0, "action d'un écran non ouvert");
            // témoin : la plaque du bon Ordre livre
            h.getLevel().setBlock(pos, ContractsContent.PLAQUE_ORDRE.get().defaultBlockState()
                    .setValue(OrderPlaqueBlock.ORDER, PlaqueOrder.SEVE), 2);
            WebActionRouter.dispatch(p, new C2SWebAction("plaque_ordre", "deliver", payload));
            check(other.progress == 5, "la plaque du bon Ordre livre, lu " + other.progress);
            h.getLevel().removeBlock(pos, false);
        });
    }

    @GameTest(template = EMPTY, batch = "ctr_place")
    public static void nonStaffCannotPlaceBoard(GameTestHelper h) {
        with(h, "CtrPose", ContractPools.EMPTY, p -> {
            ItemStack stack = new ItemStack(ContractsContent.TABLEAU_CONTRATS_ITEM.get());
            BlockPos floor = h.absolutePos(new BlockPos(1, 1, 1));
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(floor), Direction.UP, floor, false);
            BlockPlaceContext context = new BlockPlaceContext(p, InteractionHand.MAIN_HAND, stack, hit);
            check(ContractsContent.TABLEAU_CONTRATS.get().getStateForPlacement(context) == null,
                    "un joueur ne pose pas le tableau");
            TestPlayers.op(p);
            check(ContractsContent.TABLEAU_CONTRATS.get().getStateForPlacement(context) != null, "le staff le pose");
        });
    }

    @GameTest(template = EMPTY, batch = "ctr_notify")
    public static void progressNotifiesTouchedContracts(GameTestHelper h) {
        with(h, "CtrNote", ContractPools.EMPTY, p -> {
            ContractService s = ContractService.get(p.server);
            Contract c = s.addForTest(p, draft(SkyzerOrder.SEVE, ContractType.HUNT, TargetKind.ENTITY,
                    "minecraft:cow", 3), 100);
            Set<UUID> seen = new HashSet<>();
            boolean[] listening = {true};
            ContractService.addListener((player, ids) -> {
                if (listening[0]) {
                    seen.addAll(ids);
                }
            });
            s.addProgress(p, ContractType.HUNT, TargetKind.ENTITY, "minecraft:cow", 1);
            listening[0] = false;
            check(seen.contains(c.id), "l'écran est prévenu du contrat touché");
        });
    }
}
