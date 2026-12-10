package fr.eriniumgroup.skyzer.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.messenger.auto.AutoContent;
import fr.eriniumgroup.skyzer.messenger.auto.AutoOrderSettings;
import fr.eriniumgroup.skyzer.messenger.auto.AutoOrderTerminalBlockEntity;
import fr.eriniumgroup.skyzer.messenger.auto.AutoShippingSettings;
import fr.eriniumgroup.skyzer.messenger.auto.AutoShippingTerminalBlockEntity;
import fr.eriniumgroup.skyzer.messenger.auto.AutoStatus;
import fr.eriniumgroup.skyzer.messenger.auto.AutoTerminalHandlers;
import fr.eriniumgroup.skyzer.messenger.auto.AutoTriggerMode;
import fr.eriniumgroup.skyzer.messenger.auto.ShippingMode;
import fr.eriniumgroup.skyzer.shop.CartLine;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.catalog.CatalogText;
import fr.eriniumgroup.skyzer.shop.catalog.ItemMatch;
import fr.eriniumgroup.skyzer.shop.catalog.ShopCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

/**
 * Terminaux automatiques en monde (M5) : vrais blocs, vrais pas de logique, vrais vols (Comptoir à 10 blocs). Chaque test
 * a son lot, car il vide l'état des Messagers et du Comptoir.
 */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AutoTerminalGameTests {

    private static final BlockPos AT = new BlockPos(1, 1, 1);
    private static final BlockPos CHEST = new BlockPos(2, 1, 1);
    private static final BlockPos SIGNAL = new BlockPos(0, 1, 1);
    private static final long FUNDS = 100_000;

    private AutoTerminalGameTests() {}

    private static void need(GameTestHelper h, boolean cond, String msg) {
        if (!cond) {
            h.fail(msg);
        }
    }

    private static MinecraftServer server(GameTestHelper h) {
        return h.getLevel().getServer();
    }

    private static MessengerService svc(GameTestHelper h) {
        return MessengerService.get(server(h));
    }

    /** Catalogue d'essai (fer acheté 2,50, repris 1,20), un seul Comptoir à 10 blocs, un propriétaire connecté. */
    private static ServerPlayer setup(GameTestHelper h, String name) {
        ShopService shop = ShopService.get(server(h));
        shop.resetStateForTests();
        shop.reloadFrom(new ShopCatalog(List.of(), List.of(new Article("fer",
                BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT), Optional.empty(), ItemMatch.ID, OptionalLong.of(250),
                OptionalLong.of(120), OptionalLong.empty(), OptionalInt.empty(), Optional.empty(), "test", 0,
                CatalogText.of("fer", "fer"), CatalogText.EMPTY, false, false))));
        for (GlobalPos g : shop.comptoirs()) {
            shop.unregisterComptoir(g);
        }
        svc(h).resetStateForTests();
        shop.registerComptoir(GlobalPos.of(h.getLevel().dimension(), h.absolutePos(AT).east(10)));
        ServerPlayer p = TestPlayers.join(h, name);
        EconomyService.get(server(h)).credit(p.getUUID(), FUNDS, TxType.ADMIN, "test");
        return p;
    }

    private static void finish(GameTestHelper h, ServerPlayer p) {
        AutoOrderTerminalBlockEntity.queueLimitForTests(-1);
        h.setBlock(SIGNAL, Blocks.AIR);
        h.setBlock(AT, Blocks.AIR);
        ShopService shop = ShopService.get(server(h));
        for (GlobalPos g : shop.comptoirs()) {
            shop.unregisterComptoir(g);
        }
        svc(h).resetStateForTests();
        TestPlayers.leave(p);
    }

    private static long balance(GameTestHelper h, ServerPlayer p) {
        return EconomyService.get(server(h)).balance(p.getUUID());
    }

    private static AutoOrderTerminalBlockEntity orderTerminal(GameTestHelper h, ServerPlayer p, AutoTriggerMode mode,
                                                              int count, int threshold, int energy) {
        h.setBlock(AT, AutoContent.ORDER_TERMINAL.get().defaultBlockState());
        AutoOrderTerminalBlockEntity be = (AutoOrderTerminalBlockEntity) h.getBlockEntity(AT);
        be.setOwner(p);
        need(h, be.applySettings(p, new AutoOrderSettings(List.of(new CartLine("fer", count)), mode, threshold,
                Direction.EAST, false)), "réglages refusés au propriétaire");
        be.energy().setStored(energy);
        return be;
    }

    private static AutoShippingTerminalBlockEntity shippingTerminal(GameTestHelper h, ServerPlayer p, int energy) {
        h.setBlock(CHEST, Blocks.CHEST);
        h.setBlock(AT, AutoContent.SHIPPING_TERMINAL.get().defaultBlockState());
        AutoShippingTerminalBlockEntity be = (AutoShippingTerminalBlockEntity) h.getBlockEntity(AT);
        be.setOwner(p);
        need(h, be.applySettings(p, new AutoShippingSettings(ShippingMode.TOTAL_THRESHOLD, 256, Direction.EAST, false)),
                "réglages refusés au propriétaire");
        be.energy().setStored(energy);
        return be;
    }

    private static IItemHandler items(GameTestHelper h, BlockPos at) {
        BlockEntity be = h.getBlockEntity(at);
        return be.getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElseThrow(IllegalStateException::new);
    }

    private static void put(GameTestHelper h, BlockPos at, Item item, int count) {
        IItemHandler inv = items(h, at);
        for (int left = count; left > 0; left -= 64) {
            ItemHandlerHelper.insertItem(inv, new ItemStack(item, Math.min(64, left)), false);
        }
    }

    private static int count(GameTestHelper h, BlockPos at, Item item) {
        IItemHandler inv = items(h, at);
        int n = 0;
        for (int i = 0; i < inv.getSlots(); i++) {
            if (inv.getStackInSlot(i).is(item)) {
                n += inv.getStackInSlot(i).getCount();
            }
        }
        return n;
    }

    private static int trips(GameTestHelper h, java.util.UUID terminal) {
        return svc(h).statusOf(terminal, h.getLevel().getGameTime()).size();
    }

    private static void pulse(GameTestHelper h) {
        h.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        h.setBlock(SIGNAL, Blocks.AIR);
    }

    @GameTest(template = "empty3x3x3", batch = "auto_front", timeoutTicks = 600)
    public static void achatAutoParFrontRedstoneDansLeCoffre(GameTestHelper h) {
        ServerPlayer p = setup(h, "AutoFront");
        h.setBlock(CHEST, Blocks.CHEST);
        AutoOrderTerminalBlockEntity be = orderTerminal(h, p, AutoTriggerMode.REDSTONE_RISING, 16, 1, 10_000);
        h.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        h.succeedWhen(() -> {
            need(h, count(h, CHEST, Items.IRON_INGOT) == 16, "16 fer attendus dans le coffre");
            need(h, be.energy().getEnergyStored() == 8_000, "énergie après un voyage : " + be.energy().getEnergyStored());
            finish(h, p);
        });
    }

    @GameTest(template = "empty3x3x3", batch = "auto_sansfe", timeoutTicks = 200)
    public static void sansFERienNePart(GameTestHelper h) {
        ServerPlayer p = setup(h, "AutoSansFE");
        AutoOrderTerminalBlockEntity be = orderTerminal(h, p, AutoTriggerMode.REDSTONE_RISING, 16, 1, 0);
        h.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        h.runAtTickTime(100, () -> {
            need(h, be.status() == AutoStatus.NO_ENERGY, "statut : " + be.status());
            need(h, trips(h, be.terminalId()) == 0, "aucun vol sans énergie");
            need(h, balance(h, p) == FUNDS, "solde intact");
            finish(h, p);
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "auto_solde", timeoutTicks = 200)
    public static void soldeInsuffisantRienNePart(GameTestHelper h) {
        ServerPlayer p = setup(h, "AutoSolde");
        EconomyService.get(server(h)).destroy(p.getUUID(), balance(h, p), TxType.ADMIN, "test");
        AutoOrderTerminalBlockEntity be = orderTerminal(h, p, AutoTriggerMode.REDSTONE_LEVEL, 16, 1, 10_000);
        h.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        h.runAtTickTime(100, () -> {
            need(h, be.status() == AutoStatus.INSUFFICIENT_FUNDS, "statut : " + be.status());
            need(h, trips(h, be.terminalId()) == 0 && balance(h, p) == 0, "aucun vol ni débit");
            need(h, be.energy().getEnergyStored() == 10_000, "énergie intacte");
            finish(h, p);
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "auto_seuil", timeoutTicks = 700)
    public static void seuilDeStockRemplitLeCoffre(GameTestHelper h) {
        ServerPlayer p = setup(h, "AutoSeuil");
        h.setBlock(CHEST, Blocks.CHEST);
        put(h, CHEST, Items.IRON_INGOT, 10);
        AutoOrderTerminalBlockEntity be = orderTerminal(h, p, AutoTriggerMode.STORAGE_THRESHOLD, 16, 32, 100_000);
        h.runAtTickTime(600, () -> {
            need(h, count(h, CHEST, Items.IRON_INGOT) == 42, "10 + deux commandes de 16, lu " + count(h, CHEST, Items.IRON_INGOT));
            need(h, trips(h, be.terminalId()) == 0, "le seuil est atteint, plus rien ne part");
            finish(h, p);
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "auto_bloque", timeoutTicks = 600)
    public static void sortieBloqueeGardeLesObjets(GameTestHelper h) {
        ServerPlayer p = setup(h, "AutoBloque");
        h.setBlock(CHEST, Blocks.CHEST);
        put(h, CHEST, Items.DIRT, 27 * 64);
        AutoOrderTerminalBlockEntity be = orderTerminal(h, p, AutoTriggerMode.REDSTONE_RISING, 16, 1, 10_000);
        h.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        h.succeedWhen(() -> {
            need(h, count(h, AT, Items.IRON_INGOT) == 16, "le fer attend dans le tampon du terminal");
            need(h, be.status() == AutoStatus.OUTPUT_BLOCKED, "statut : " + be.status());
            finish(h, p);
        });
    }

    @GameTest(template = "empty3x3x3", batch = "auto_tremie", timeoutTicks = 600)
    public static void unCableTireDuTampon(GameTestHelper h) {
        ServerPlayer p = setup(h, "AutoTremie");
        BlockPos under = AT.below();
        h.setBlock(under, Blocks.HOPPER);
        orderTerminal(h, p, AutoTriggerMode.REDSTONE_RISING, 16, 1, 10_000);
        h.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK);
        h.succeedWhen(() -> {
            need(h, count(h, under, Items.IRON_INGOT) == 16, "la trémie reçoit le fer du tampon");
            h.setBlock(under, Blocks.AIR);
            finish(h, p);
        });
    }

    @GameTest(template = "empty3x3x3", batch = "auto_file", timeoutTicks = 900)
    public static void frontMontantPendantUnVolAchatAuRetour(GameTestHelper h) {
        ServerPlayer p = setup(h, "AutoFile");
        h.setBlock(CHEST, Blocks.CHEST);
        AutoOrderTerminalBlockEntity be = orderTerminal(h, p, AutoTriggerMode.REDSTONE_RISING, 16, 1, 10_000);
        pulse(h);
        long[] afterFirst = new long[1];
        h.runAtTickTime(22, () -> {
            afterFirst[0] = balance(h, p);
            need(h, afterFirst[0] < FUNDS, "le premier achat est débité");
            pulse(h);
        });
        h.runAtTickTime(44, () -> {
            need(h, be.pendingTriggers() == 1 && be.status() == AutoStatus.QUEUED,
                    "en file : " + be.pendingTriggers() + " " + be.status());
            need(h, balance(h, p) == afterFirst[0], "pas de second débit tant que le Messager est parti");
        });
        h.runAtTickTime(700, () -> {
            need(h, count(h, CHEST, Items.IRON_INGOT) == 32, "deux livraisons : " + count(h, CHEST, Items.IRON_INGOT));
            need(h, be.energy().getEnergyStored() == 6_000 && be.pendingTriggers() == 0, "deux voyages payés");
            finish(h, p);
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "auto_filepleine", timeoutTicks = 900)
    public static void fileBorneeAuMax(GameTestHelper h) {
        ServerPlayer p = setup(h, "AutoPleine");
        h.setBlock(CHEST, Blocks.CHEST);
        AutoOrderTerminalBlockEntity.queueLimitForTests(2);
        AutoOrderTerminalBlockEntity be = orderTerminal(h, p, AutoTriggerMode.REDSTONE_RISING, 16, 1, 100_000);
        pulse(h);
        h.runAtTickTime(22, () -> {
            for (int i = 0; i < 5; i++) {
                pulse(h);
            }
            need(h, be.pendingTriggers() == 2 && be.status() == AutoStatus.QUEUE_FULL,
                    "file bornée : " + be.pendingTriggers() + " " + be.status());
        });
        h.runAtTickTime(800, () -> {
            need(h, count(h, CHEST, Items.IRON_INGOT) == 48, "trois livraisons au total : " + count(h, CHEST, Items.IRON_INGOT));
            need(h, be.pendingTriggers() == 0 && trips(h, be.terminalId()) == 0, "plus rien ne part");
            finish(h, p);
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "auto_annule", timeoutTicks = 800)
    public static void soldeInsuffisantAuDepartRetireLeDeclenchement(GameTestHelper h) {
        ServerPlayer p = setup(h, "AutoAnnule");
        h.setBlock(CHEST, Blocks.CHEST);
        AutoOrderTerminalBlockEntity be = orderTerminal(h, p, AutoTriggerMode.REDSTONE_RISING, 16, 1, 10_000);
        pulse(h);
        h.runAtTickTime(22, () -> {
            pulse(h);
            EconomyService.get(server(h)).destroy(p.getUUID(), balance(h, p), TxType.ADMIN, "test");
        });
        h.runAtTickTime(600, () -> {
            need(h, be.status() == AutoStatus.INSUFFICIENT_FUNDS, "statut : " + be.status());
            need(h, be.pendingTriggers() == 0 && trips(h, be.terminalId()) == 0, "déclenchement abandonné");
            need(h, be.energy().getEnergyStored() == 8_000 && balance(h, p) == 0, "ni énergie ni argent pris");
            need(h, count(h, CHEST, Items.IRON_INGOT) == 16, "seul le premier achat est livré");
            finish(h, p);
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "auto_expedition", timeoutTicks = 800)
    public static void expeditionAutoPartA256EtPasAvant(GameTestHelper h) {
        ServerPlayer p = setup(h, "AutoExp");
        AutoShippingTerminalBlockEntity be = shippingTerminal(h, p, 10_000);
        put(h, CHEST, Items.IRON_INGOT, 255);
        h.runAtTickTime(60, () -> {
            need(h, trips(h, be.terminalId()) == 0 && be.status() == AutoStatus.BELOW_THRESHOLD, "rien sous 256 : " + be.status());
            put(h, CHEST, Items.IRON_INGOT, 1);
        });
        h.runAtTickTime(85, () -> {
            need(h, trips(h, be.terminalId()) == 1, "un vol de 256");
            need(h, count(h, CHEST, Items.IRON_INGOT) == 0, "le coffre est vidé");
            put(h, CHEST, Items.IRON_INGOT, 300);
        });
        h.runAtTickTime(106, () -> {
            need(h, trips(h, be.terminalId()) == 1, "pas de second vol sans Messager libre");
            need(h, count(h, CHEST, Items.IRON_INGOT) == 300, "le lot suivant attend dans le coffre");
        });
        h.runAtTickTime(700, () -> {
            need(h, count(h, CHEST, Items.IRON_INGOT) == 0 && trips(h, be.terminalId()) == 0, "second départ terminé");
            // 556 fer à 1,20 moins deux ports de 1,10 environ : le solde a monté d'au moins 600 centièmes
            need(h, balance(h, p) > FUNDS + 60_000, "ventes créditées : " + balance(h, p));
            need(h, be.energy().getEnergyStored() == 6_000, "deux voyages");
            finish(h, p);
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "auto_expsansfe", timeoutTicks = 200)
    public static void expeditionSansFERienNePart(GameTestHelper h) {
        ServerPlayer p = setup(h, "AutoExpFE");
        AutoShippingTerminalBlockEntity be = shippingTerminal(h, p, 0);
        put(h, CHEST, Items.IRON_INGOT, 256);
        h.runAtTickTime(60, () -> {
            need(h, be.status() == AutoStatus.NO_ENERGY, "statut : " + be.status());
            need(h, trips(h, be.terminalId()) == 0 && count(h, CHEST, Items.IRON_INGOT) == 256, "rien ne bouge");
            finish(h, p);
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "auto_invendable", timeoutTicks = 200)
    public static void lesObjetsNonRachetablesRestentDansLeCoffre(GameTestHelper h) {
        ServerPlayer p = setup(h, "AutoInvend");
        AutoShippingTerminalBlockEntity be = shippingTerminal(h, p, 10_000);
        put(h, CHEST, Items.DIRT, 64);
        put(h, CHEST, Items.IRON_INGOT, 256);
        h.runAtTickTime(30, () -> {
            need(h, count(h, CHEST, Items.DIRT) == 64, "la terre reste");
            need(h, count(h, CHEST, Items.IRON_INGOT) == 0, "le fer est parti");
            need(h, trips(h, be.terminalId()) == 1, "un seul vol");
            finish(h, p);
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "auto_recettes")
    public static void lesRecettesExistentAvecEtSansMekanism(GameTestHelper h) {
        // Mekanism est absent du lancement de développement : ce sont les jumelles Create qui doivent être chargées.
        var outputs = new java.util.HashSet<String>();
        for (var r : server(h).getRecipeManager().getRecipes()) {
            ItemStack out = r.getResultItem(server(h).registryAccess());
            if (!out.isEmpty()) {
                outputs.add(BuiltInRegistries.ITEM.getKey(out.getItem()).toString());
            }
        }
        for (String id : List.of("messenger_speed_upgrade_1", "messenger_speed_upgrade_2", "messenger_speed_upgrade_3",
                "messenger_cargo_upgrade_1", "messenger_cargo_upgrade_2", "messenger_cargo_upgrade_3",
                "messenger_swarm_upgrade", "messenger_dimensional_jump_upgrade", "auto_order_terminal",
                "auto_shipping_terminal")) {
            need(h, outputs.contains("skyzer_beyond:" + id), "recette absente : " + id);
        }
        h.succeed();
    }

    private static JsonObject orderJson(int lines, int threshold, String face) {
        JsonObject o = new JsonObject();
        JsonArray a = new JsonArray();
        for (int i = 0; i < lines; i++) {
            JsonObject l = new JsonObject();
            l.addProperty("id", "fer");
            l.addProperty("count", 16);
            a.add(l);
        }
        o.add("lines", a);
        o.addProperty("trigger", "redstone_level");
        o.addProperty("threshold", threshold);
        o.addProperty("outputFace", face);
        o.addProperty("allowComputer", false);
        return o;
    }

    @GameTest(template = "empty3x3x3", batch = "auto_autrui")
    public static void reglagesRefusesAUnAutreJoueur(GameTestHelper h) {
        ServerPlayer p = setup(h, "AutoOwner");
        ServerPlayer other = TestPlayers.join(h, "AutoOther");
        try {
            AutoOrderTerminalBlockEntity be = orderTerminal(h, p, AutoTriggerMode.REDSTONE_RISING, 16, 1, 0);
            need(h, !AutoTerminalHandlers.save(other, be, orderJson(1, 8, "up")), "un autre joueur ne règle rien");
            need(h, be.settings().trigger() == AutoTriggerMode.REDSTONE_RISING, "réglages inchangés");
            need(h, AutoTerminalHandlers.save(p, be, orderJson(1, 8, "up")), "le propriétaire règle son terminal");
            need(h, be.settings().outputFace() == Direction.UP && be.settings().threshold() == 8, "réglages appliqués");
            h.succeed();
        } finally {
            TestPlayers.leave(other);
            finish(h, p);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "auto_bornes")
    public static void reglagesHorsBornesRefuses(GameTestHelper h) {
        ServerPlayer p = setup(h, "AutoBornes");
        try {
            AutoOrderTerminalBlockEntity be = orderTerminal(h, p, AutoTriggerMode.REDSTONE_RISING, 16, 1, 0);
            var before = be.settings();
            need(h, !AutoTerminalHandlers.save(p, be, orderJson(12, 8, "up")), "12 lignes refusées");
            need(h, !AutoTerminalHandlers.save(p, be, orderJson(1, 0, "up")), "seuil 0 refusé");
            need(h, !AutoTerminalHandlers.save(p, be, orderJson(1, 8, "sideways")), "face inconnue refusée");
            need(h, be.settings().equals(before), "aucun réglage partiel");
            h.succeed();
        } finally {
            finish(h, p);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "auto_patch")
    public static void etatEnPatchSeulementAuChangement(GameTestHelper h) {
        ServerPlayer p = setup(h, "AutoPatch");
        try {
            AutoOrderTerminalBlockEntity be = orderTerminal(h, p, AutoTriggerMode.REDSTONE_RISING, 16, 1, 0);
            AutoTerminalHandlers.remember(p, be);
            be.energy().setStored(500);
            JsonObject patch = AutoTerminalHandlers.patchFor(p, be).orElse(new JsonObject());
            need(h, patch.keySet().equals(java.util.Set.of("energy")), "seule l'énergie a changé : " + patch);
            need(h, AutoTerminalHandlers.patchFor(p, be).isEmpty(), "rien de neuf : aucun paquet");
            be.trigger(List.of(new CartLine("fer", 1)), "test");
            patch = AutoTerminalHandlers.patchFor(p, be).orElse(new JsonObject());
            need(h, patch.has("pending") && patch.get("pending").getAsInt() == 1, "la file apparaît : " + patch);
            h.succeed();
        } finally {
            finish(h, p);
        }
    }
}
