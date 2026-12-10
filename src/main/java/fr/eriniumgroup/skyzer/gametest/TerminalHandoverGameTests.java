package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import fr.eriniumgroup.skyzer.messenger.MessengerConfig;
import fr.eriniumgroup.skyzer.messenger.MessengerContent;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.messenger.auto.AutoContent;
import fr.eriniumgroup.skyzer.messenger.auto.AutoOrderSettings;
import fr.eriniumgroup.skyzer.messenger.auto.AutoOrderTerminalBlockEntity;
import fr.eriniumgroup.skyzer.messenger.auto.AutoShippingSettings;
import fr.eriniumgroup.skyzer.messenger.auto.AutoShippingTerminalBlockEntity;
import fr.eriniumgroup.skyzer.messenger.auto.AutoStatus;
import fr.eriniumgroup.skyzer.messenger.auto.AutoTerminalMenu;
import fr.eriniumgroup.skyzer.messenger.auto.AutoTriggerMode;
import fr.eriniumgroup.skyzer.messenger.auto.ShippingMode;
import fr.eriniumgroup.skyzer.messenger.terminal.AbstractTerminalBlockEntity;
import fr.eriniumgroup.skyzer.messenger.terminal.OrderTerminalBlockEntity;
import fr.eriniumgroup.skyzer.messenger.terminal.TerminalMenu;
import fr.eriniumgroup.skyzer.shop.CartLine;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.catalog.CatalogText;
import fr.eriniumgroup.skyzer.shop.catalog.ItemMatch;
import fr.eriniumgroup.skyzer.shop.catalog.RepRequirement;
import fr.eriniumgroup.skyzer.shop.catalog.ShopCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Terminaux : changement de mains, terminal jamais reposé, expédition refusée, maj-clic partiel, déclenchements
 * impossibles. Un lot par test (état partagé) ; le volume de travail est vidé (la structure peut naître dans le terrain).
 */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TerminalHandoverGameTests {

    private static final BlockPos AT = new BlockPos(1, 1, 1);
    private static final BlockPos CHEST = new BlockPos(2, 1, 1);
    private static final long FUNDS = 100_000;
    private static final long T0 = 1_000_000L;

    private TerminalHandoverGameTests() {}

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

    private static Article article(String id, Item item, Optional<RepRequirement> reputation) {
        return new Article(id, BuiltInRegistries.ITEM.getKey(item), Optional.empty(), ItemMatch.ID, OptionalLong.of(250),
                OptionalLong.of(120), OptionalLong.empty(), OptionalInt.empty(), reputation, "test", 0,
                CatalogText.of(id, id), CatalogText.EMPTY, false, false);
    }

    private static void catalog(GameTestHelper h, Article... articles) {
        ShopService.get(server(h)).reloadFrom(new ShopCatalog(List.of(), List.of(articles)));
    }

    private static void setup(GameTestHelper h) {
        for (BlockPos p : BlockPos.betweenClosed(0, 0, 0, 2, 2, 2)) {
            h.setBlock(p.immutable(), Blocks.AIR);
        }
        ShopService shop = ShopService.get(server(h));
        shop.resetStateForTests();
        catalog(h, article("fer", Items.IRON_INGOT, Optional.empty()), article("epee", Items.IRON_SWORD, Optional.empty()));
        for (GlobalPos g : shop.comptoirs()) {
            shop.unregisterComptoir(g);
        }
        svc(h).resetStateForTests();
        shop.registerComptoir(GlobalPos.of(h.getLevel().dimension(), h.absolutePos(AT).east(10)));
    }

    private static ServerPlayer player(GameTestHelper h, String name, long funds) {
        ServerPlayer p = TestPlayers.join(h, name);
        if (funds > 0) {
            EconomyService.get(server(h)).credit(p.getUUID(), funds, TxType.ADMIN, "test");
        }
        return p;
    }

    private static void cleanup(GameTestHelper h, ServerPlayer... players) {
        h.setBlock(AT, Blocks.AIR);
        h.setBlock(CHEST, Blocks.AIR);
        ShopService shop = ShopService.get(server(h));
        for (GlobalPos g : shop.comptoirs()) {
            shop.unregisterComptoir(g);
        }
        svc(h).resetStateForTests();
        for (ServerPlayer p : players) {
            TestPlayers.leave(p);
        }
    }

    private static long balance(GameTestHelper h, ServerPlayer p) {
        return EconomyService.get(server(h)).balance(p.getUUID());
    }

    private static <T extends AbstractTerminalBlockEntity> T place(GameTestHelper h, Block block, Class<T> type) {
        h.setBlock(AT, block.defaultBlockState());
        return type.cast(h.getBlockEntity(AT));
    }

    private static int count(IItemHandler inv, Item item) {
        int n = 0;
        for (int i = 0; i < inv.getSlots(); i++) {
            if (inv.getStackInSlot(i).is(item)) {
                n += inv.getStackInSlot(i).getCount();
            }
        }
        return n;
    }

    private static List<Mail> lost(GameTestHelper h, ServerPlayer p) {
        return MailService.get(server(h)).inbox(p.getUUID()).stream()
                .filter(m -> m.kind() == MailKind.TERMINAL_LOST).toList();
    }

    @GameTest(template = "empty3x3x3", batch = "reprise_autrejoueur")
    public static void unAutreProprietaireRepartANeuf(GameTestHelper h) {
        setup(h);
        ServerPlayer a = player(h, "RepA", FUNDS);
        ServerPlayer b = player(h, "RepB", FUNDS);
        try {
            AutoOrderTerminalBlockEntity be = place(h, AutoContent.ORDER_TERMINAL.get(), AutoOrderTerminalBlockEntity.class);
            be.setOwner(a);
            List<CartLine> lines = List.of(new CartLine("fer", 16));
            need(h, be.applySettings(a, new AutoOrderSettings(lines, AutoTriggerMode.COMPUTER, 8, Direction.UP, true)),
                    "réglages refusés");
            need(h, be.trigger(lines, "test"), "déclenchement refusé");
            UUID old = be.terminalId();
            need(h, svc(h).placeOrder(old, a.getUUID(), lines).ok(), "commande en file refusée");
            need(h, balance(h, a) < FUNDS, "commande débitée");
            CompoundTag saved = be.saveWithoutMetadata();
            h.setBlock(AT, Blocks.AIR);
            AutoOrderTerminalBlockEntity next = place(h, AutoContent.ORDER_TERMINAL.get(), AutoOrderTerminalBlockEntity.class);
            next.load(saved);
            next.setOwner(b);
            need(h, !next.terminalId().equals(old), "identifiant neuf attendu");
            need(h, next.settings().equals(AutoOrderSettings.DEFAULT) && !next.allowComputer(), "réglages par défaut attendus");
            need(h, next.pendingTriggers() == 0, "déclenchements de l'ancien vidés");
            need(h, svc(h).queueSize(old) == 0 && svc(h).queueSize(next.terminalId()) == 0, "aucun voyage ne passe au nouveau");
            need(h, balance(h, a) == FUNDS && balance(h, b) == FUNDS, "ancien remboursé, nouveau intact");
            need(h, lost(h, a).size() == 1 && lost(h, b).isEmpty(), "courrier à l'ancien seulement");
            need(h, svc(h).terminal(next.terminalId()).map(r -> b.getUUID().equals(r.owner())).orElse(false),
                    "inscrit au nom du nouveau");
            h.succeed();
        } finally {
            cleanup(h, a, b);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "reprise_livraisonattente")
    public static void laLivraisonEnAttenteResteALAncien(GameTestHelper h) {
        setup(h);
        ServerPlayer a = player(h, "AttA", FUNDS);
        ServerPlayer b = player(h, "AttB", 0);
        try {
            OrderTerminalBlockEntity be = place(h, MessengerContent.ORDER_TERMINAL.get(), OrderTerminalBlockEntity.class);
            be.setOwner(a);
            for (int i = 0; i < be.buffer().getSlots(); i++) {
                be.buffer().setStackInSlot(i, new ItemStack(Items.DIRT, 64));
            }
            need(h, svc(h).placeOrder(be.terminalId(), a.getUUID(), List.of(new CartLine("fer", 10))).ok(), "commande");
            svc(h).step(server(h), T0);
            svc(h).step(server(h), T0 + 7000);
            svc(h).step(server(h), T0 + 14000);
            UUID old = be.terminalId();
            need(h, svc(h).pendingStacks(old) == 1, "livraison en attente, tampon plein");
            long paid = balance(h, a);
            CompoundTag saved = be.saveWithoutMetadata();
            saved.remove("Buffer"); // le démontage rend le tampon : l'objet n'emporte rien
            h.setBlock(AT, Blocks.AIR);
            OrderTerminalBlockEntity next = place(h, MessengerContent.ORDER_TERMINAL.get(), OrderTerminalBlockEntity.class);
            next.load(saved);
            next.setOwner(b);
            svc(h).step(server(h), T0 + 20000);
            need(h, svc(h).pendingStacks(old) == 0 && count(next.buffer(), Items.IRON_INGOT) == 0,
                    "rien dans le tampon du nouveau");
            List<Mail> mails = lost(h, a);
            need(h, mails.size() == 1 && mails.get(0).items().stream().mapToInt(ItemStack::getCount).sum() == 10,
                    "les 10 lingots vont au Relais postal de l'ancien");
            need(h, balance(h, a) == paid, "livraison payée une fois, pas remboursée en plus");
            h.succeed();
        } finally {
            cleanup(h, a, b);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "reprise_jamaisrepose")
    public static void unTerminalJamaisReposeRembourseSaFile(GameTestHelper h) {
        setup(h);
        ServerPlayer a = player(h, "PerduA", FUNDS);
        try {
            OrderTerminalBlockEntity be = place(h, MessengerContent.ORDER_TERMINAL.get(), OrderTerminalBlockEntity.class);
            be.setOwner(a);
            UUID id = be.terminalId();
            need(h, svc(h).placeOrder(id, a.getUUID(), List.of(new CartLine("fer", 10))).ok(), "commande");
            h.setBlock(AT, Blocks.AIR);
            long grace = MessengerConfig.removedTerminalGraceTicks();
            svc(h).step(server(h), T0);
            svc(h).step(server(h), T0 + grace - 1);
            need(h, svc(h).queueSize(id) == 1, "la file attend la repose pendant le délai");
            svc(h).step(server(h), T0 + grace);
            need(h, svc(h).queueSize(id) == 0, "file soldée après le délai");
            need(h, balance(h, a) == FUNDS, "achat et port remboursés : " + balance(h, a));
            need(h, lost(h, a).size() == 1, "un courrier au propriétaire");
            h.succeed();
        } finally {
            cleanup(h, a);
        }
    }

    private static AutoShippingTerminalBlockEntity shipping(GameTestHelper h, ServerPlayer p, int iron) {
        h.setBlock(CHEST, Blocks.CHEST);
        AutoShippingTerminalBlockEntity be = place(h, AutoContent.SHIPPING_TERMINAL.get(),
                AutoShippingTerminalBlockEntity.class);
        be.setOwner(p);
        need(h, be.applySettings(p, new AutoShippingSettings(ShippingMode.ASAP, 1, Direction.EAST, false)), "réglages");
        be.energy().setStored(10_000);
        ItemHandlerHelper.insertItem(chest(h), new ItemStack(Items.IRON_INGOT, iron), false);
        return be;
    }

    private static IItemHandler chest(GameTestHelper h) {
        return h.getBlockEntity(CHEST).getCapability(ForgeCapabilities.ITEM_HANDLER, null)
                .orElseThrow(IllegalStateException::new);
    }

    private static Article reserve() {
        return article("fer", Items.IRON_INGOT, Optional.of(new RepRequirement(SkyzerOrder.SEVE, 2)));
    }

    @GameTest(template = "empty3x3x3", batch = "reprise_reputation", timeoutTicks = 200)
    public static void unArticleAReputationNEstNiAccepteNiExpedie(GameTestHelper h) {
        setup(h);
        catalog(h, reserve());
        ServerPlayer p = player(h, "RepArt", FUNDS);
        AutoShippingTerminalBlockEntity be = shipping(h, p, 64);
        need(h, !be.buffer().isItemValid(0, new ItemStack(Items.IRON_INGOT)), "refusé à la saisie dans le tampon");
        h.runAtTickTime(80, () -> {
            need(h, svc(h).statusOf(be.terminalId(), h.getLevel().getGameTime()).isEmpty(), "aucun départ");
            need(h, balance(h, p) == FUNDS && count(chest(h), Items.IRON_INGOT) == 64, "ni port ni objet pris");
            cleanup(h, p);
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "reprise_suspension", timeoutTicks = 800)
    public static void unVoyageEntierementRefuseSuspendLeTerminal(GameTestHelper h) {
        setup(h);
        ServerPlayer p = player(h, "RepSusp", FUNDS);
        AutoShippingTerminalBlockEntity be = shipping(h, p, 64);
        UUID id = be.terminalId();
        long[] after = new long[1];
        h.startSequence()
                .thenWaitUntil(() -> need(h, !svc(h).statusOf(id, h.getLevel().getGameTime()).isEmpty(), "départ attendu"))
                .thenExecute(() -> catalog(h, reserve())) // devient réservé pendant le vol : refusé à l'arrivée
                .thenWaitUntil(() -> need(h, svc(h).suspended(id), "suspension attendue"))
                .thenExecute(() -> {
                    catalog(h, article("fer", Items.IRON_INGOT, Optional.empty()));
                    after[0] = balance(h, p);
                })
                .thenIdle(160)
                .thenExecute(() -> {
                    need(h, be.status() == AutoStatus.SUSPENDED, "statut : " + be.status());
                    need(h, svc(h).statusOf(id, h.getLevel().getGameTime()).isEmpty(), "pas de nouveau départ");
                    need(h, balance(h, p) == after[0], "aucun port de plus");
                    need(h, count(be.buffer(), Items.IRON_INGOT) == 64, "la cargaison refusée est revenue au tampon");
                    need(h, be.applySettings(p, be.settings()) && !svc(h).suspended(id), "enregistrer relance");
                    cleanup(h, p);
                })
                .thenSucceed();
    }

    /** Maj-clic partiel dans les deux sens : l'entité doit être marquée modifiée. */
    private static void partialShiftClicks(GameTestHelper h, ServerPlayer p, AbstractContainerMenu menu,
                                           AbstractTerminalBlockEntity be, int bufferSlots) {
        LevelChunk chunk = h.getLevel().getChunkAt(h.absolutePos(AT));
        var inv = p.getInventory();
        // Retrait partiel : l'inventaire n'a de place que pour 4 lingots.
        for (int i = 0; i < inv.items.size(); i++) {
            inv.items.set(i, new ItemStack(Items.COBBLESTONE, 64));
        }
        inv.items.set(9, new ItemStack(Items.IRON_INGOT, 60));
        be.buffer().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 64));
        chunk.setUnsaved(false);
        menu.quickMoveStack(p, 0);
        need(h, be.buffer().getStackInSlot(0).getCount() == 60, "retrait partiel attendu");
        need(h, chunk.isUnsaved(), "retrait partiel : entité non marquée modifiée");
        // Fusion : 4 lingots de l'inventaire complètent la pile du tampon, aucune autre case n'est libre.
        inv.items.set(9, new ItemStack(Items.IRON_INGOT, 4));
        for (int i = 1; i < bufferSlots; i++) {
            be.buffer().setStackInSlot(i, new ItemStack(Items.DIRT, 64));
        }
        chunk.setUnsaved(false);
        menu.quickMoveStack(p, bufferSlots); // première case de l'inventaire principal (items[9])
        need(h, be.buffer().getStackInSlot(0).getCount() == 64, "fusion attendue");
        need(h, chunk.isUnsaved(), "fusion : entité non marquée modifiée");
    }

    @GameTest(template = "empty3x3x3", batch = "reprise_majclic")
    public static void leMajClicPartielMarqueLeTerminalManuel(GameTestHelper h) {
        setup(h);
        ServerPlayer p = player(h, "MajMan", 0);
        try {
            h.setBlock(AT, MessengerContent.SHIPPING_TERMINAL.get().defaultBlockState());
            AbstractTerminalBlockEntity be = (AbstractTerminalBlockEntity) h.getBlockEntity(AT);
            be.setOwner(p);
            TerminalMenu menu = new TerminalMenu(1, p.getInventory(), h.absolutePos(AT), true, true, be.buffer(),
                    be.upgrades());
            partialShiftClicks(h, p, menu, be, AbstractTerminalBlockEntity.BUFFER_SLOTS);
            h.succeed();
        } finally {
            cleanup(h, p);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "reprise_majclicauto")
    public static void leMajClicPartielMarqueLeTerminalAutomatique(GameTestHelper h) {
        setup(h);
        ServerPlayer p = player(h, "MajAuto", 0);
        try {
            AutoShippingTerminalBlockEntity be = place(h, AutoContent.SHIPPING_TERMINAL.get(),
                    AutoShippingTerminalBlockEntity.class);
            be.setOwner(p);
            AutoTerminalMenu menu = new AutoTerminalMenu(1, p.getInventory(), h.absolutePos(AT), true, be.buffer(),
                    be.upgrades());
            partialShiftClicks(h, p, menu, be, 9);
            h.succeed();
        } finally {
            cleanup(h, p);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "reprise_tropgros")
    public static void unDeclenchementImpossibleEstRefuseEtRetire(GameTestHelper h) {
        setup(h);
        ServerPlayer p = player(h, "TropGros", FUNDS);
        try {
            AutoOrderTerminalBlockEntity be = place(h, AutoContent.ORDER_TERMINAL.get(), AutoOrderTerminalBlockEntity.class);
            be.setOwner(p);
            be.energy().setStored(be.energy().getMaxEnergyStored());
            // 200 épées = 200 piles, soit 23 voyages de 9 : plus que la file (16).
            List<CartLine> big = List.of(new CartLine("epee", 200));
            need(h, be.applySettings(p, new AutoOrderSettings(big, AutoTriggerMode.COMPUTER, 1, Direction.EAST, false)),
                    "réglages");
            need(h, be.trigger(big, "test"), "mis en file");
            be.step();
            need(h, be.pendingTriggers() == 0, "la tête impossible est retirée");
            need(h, be.status() == AutoStatus.TOO_LARGE, "statut : " + be.status());
            need(h, balance(h, p) == FUNDS, "rien débité");
            need(h, be.trigger(big, "test"), "mis en file");
            need(h, be.applySettings(p, new AutoOrderSettings(List.of(new CartLine("fer", 1)), AutoTriggerMode.COMPUTER,
                    1, Direction.EAST, false)), "réglages");
            need(h, be.pendingTriggers() == 0, "lignes changées : file vidée");
            // Seuil de stock sans stockage en sortie : refusé, pas d'achat sans fin.
            need(h, be.applySettings(p, new AutoOrderSettings(List.of(new CartLine("fer", 1)),
                    AutoTriggerMode.STORAGE_THRESHOLD, 64, Direction.EAST, false)), "réglages");
            be.step();
            need(h, be.status() == AutoStatus.UNREADABLE_OUTPUT, "statut : " + be.status());
            need(h, svc(h).queueSize(be.terminalId()) == 0 && balance(h, p) == FUNDS, "aucun achat");
            h.succeed();
        } finally {
            cleanup(h, p);
        }
    }
}
