package fr.eriniumgroup.skyzer.gametest;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.crew.Crest;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.exchange.ExchangeContent;
import fr.eriniumgroup.skyzer.exchange.order.BuyOrder;
import fr.eriniumgroup.skyzer.exchange.order.OrderData;
import fr.eriniumgroup.skyzer.exchange.order.OrderService;
import fr.eriniumgroup.skyzer.exchange.order.OrderWebActions;
import fr.eriniumgroup.skyzer.exchange.stall.OfferMode;
import fr.eriniumgroup.skyzer.exchange.stall.StallBlockEntity;
import fr.eriniumgroup.skyzer.exchange.stall.StallOffer;
import fr.eriniumgroup.skyzer.exchange.stall.StallTrading;
import fr.eriniumgroup.skyzer.exchange.stall.StallWebActions;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import fr.eriniumgroup.skyzer.mail.relay.MailTaken;
import fr.eriniumgroup.skyzer.messenger.MessengerContent;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.messenger.auto.AutoContent;
import fr.eriniumgroup.skyzer.messenger.auto.AutoShippingTerminalBlockEntity;
import fr.eriniumgroup.skyzer.messenger.auto.AutoStatus;
import fr.eriniumgroup.skyzer.messenger.terminal.AbstractTerminalBlockEntity;
import fr.eriniumgroup.skyzer.messenger.terminal.ShippingTerminalBlockEntity;
import fr.eriniumgroup.skyzer.messenger.terminal.TerminalHandlers;
import fr.eriniumgroup.skyzer.shop.CartLine;
import fr.eriniumgroup.skyzer.shop.OrderChannel;
import fr.eriniumgroup.skyzer.shop.SaleResult;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.catalog.ArticleMarket;
import fr.eriniumgroup.skyzer.shop.catalog.CatalogText;
import fr.eriniumgroup.skyzer.shop.catalog.ItemMatch;
import fr.eriniumgroup.skyzer.shop.catalog.ShopCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

/**
 * Argent et objets après un arrêt brutal (un fichier plus vieux que l'autre), stock et limites du Comptoir, garde-fous des
 * Étals, terminal partagé, outils du staff.
 */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MoneySafetyGameTests {

    private static final BlockPos AT = new BlockPos(1, 2, 1);
    private static final BlockPos BELOW = new BlockPos(1, 1, 1);

    private MoneySafetyGameTests() {}

    /** Joueurs, catalogue, terminaux et Comptoir d'un essai ; tout est remis à zéro à la fin. */
    private static final class Bench implements AutoCloseable {
        final GameTestHelper h;
        final MinecraftServer server;
        final List<ServerPlayer> players = new ArrayList<>();
        final String suffix = Long.toString(System.nanoTime() % 1_000_000, 36);

        Bench(GameTestHelper h) {
            this.h = h;
            this.server = h.getLevel().getServer();
            clean();
        }

        ServerPlayer join(String name) {
            ServerPlayer p = TestPlayers.join(h, name + suffix);
            eco().credit(p.getUUID(), 1_000_000, TxType.ADMIN, "essai");
            players.add(p);
            return p;
        }

        EconomyService eco() {
            return EconomyService.get(server);
        }

        MessengerService svc() {
            return MessengerService.get(server);
        }

        ShopService shop() {
            return ShopService.get(server);
        }

        long now() {
            return server.overworld().getGameTime();
        }

        void sell(OptionalLong stock, ArticleMarket market) {
            shop().reloadFrom(new ShopCatalog(List.of(), List.of(new Article("fer", BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT),
                    Optional.empty(), ItemMatch.ID, OptionalLong.of(250), OptionalLong.of(120), stock, OptionalInt.empty(), Optional.empty(),
                    "test", 0, CatalogText.of("fer", "fer"), CatalogText.EMPTY, false, false, Optional.ofNullable(market)))));
        }

        void comptoir(int far) {
            shop().registerComptoir(GlobalPos.of(h.getLevel().dimension(), h.absolutePos(AT).east(far)));
        }

        ShippingTerminalBlockEntity shipping(ServerPlayer owner) {
            h.setBlock(AT, MessengerContent.SHIPPING_TERMINAL.get().defaultBlockState());
            ShippingTerminalBlockEntity be = (ShippingTerminalBlockEntity) h.getBlockEntity(AT);
            be.setOwner(owner);
            return be;
        }

        void check(boolean ok, String message) {
            if (!ok) {
                throw new net.minecraft.gametest.framework.GameTestAssertException(message);
            }
        }

        private void clean() {
            shop().resetStateForTests();
            for (GlobalPos g : shop().comptoirs()) {
                shop().unregisterComptoir(g);
            }
            svc().resetStateForTests();
        }

        @Override
        public void close() {
            players.forEach(TestPlayers::leave);
            h.setBlock(AT, Blocks.AIR);
            h.setBlock(BELOW, Blocks.AIR);
            clean();
        }
    }

    private static int iron(AbstractTerminalBlockEntity be) {
        int n = 0;
        for (int i = 0; i < be.buffer().getSlots(); i++) {
            n += be.buffer().getStackInSlot(i).is(Items.IRON_INGOT) ? be.buffer().getStackInSlot(i).getCount() : 0;
        }
        return n;
    }

    private static CompoundTag kept(ServerPlayer p) {
        CompoundTag t = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, t);
        return t;
    }

    // --- arrêts brutaux ---

    @GameTest(template = "empty3x3x3", batch = "safety_solde")
    public static void leSoldeSuitLInventaireQuandUnFichierEstPlusVieux(GameTestHelper h) {
        try (Bench b = new Bench(h)) {
            ServerPlayer p = b.join("Sold");
            CompoundTag old = kept(p).copy();
            b.eco().credit(p.getUUID(), 700, TxType.DEPOSIT, "essai");
            b.eco().handled(p, 700);
            long full = b.eco().balance(p.getUUID());
            // Le fichier du joueur est plus vieux : il a encore ses pièces, le dépôt ne doit pas compter deux fois.
            CompoundTag after = kept(p).copy();
            old.putLong("skyzer_money_total", after.getLong("skyzer_money_total") - 700);
            p.getPersistentData().put(Player.PERSISTED_NBT_TAG, old);
            b.eco().touch(p);
            b.check(b.eco().balance(p.getUUID()) == full - 700, "dépôt compté deux fois : " + b.eco().balance(p.getUUID()));
            // L'inverse : le joueur a payé avec ses pièces, le compte l'ignore.
            p.getPersistentData().put(Player.PERSISTED_NBT_TAG, after);
            b.eco().touch(p);
            b.check(b.eco().balance(p.getUUID()) == full, "dépôt perdu : " + b.eco().balance(p.getUUID()));
            b.eco().touch(p);
            b.check(b.eco().balance(p.getUUID()) == full, "une seule correction");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "safety_courrier")
    public static void unObjetPrisAuCourrierNEstNiDoubleNiPerdu(GameTestHelper h) {
        try (Bench b = new Bench(h)) {
            ServerPlayer p = b.join("Post");
            MailService mail = MailService.get(b.server);
            Mail m = Mail.create(MailKind.DELIVERY, "essai", Component.literal("essai"), "", List.of(new ItemStack(Items.DIAMOND, 5), new ItemStack(Items.EMERALD, 3)), 0);
            mail.deliver(p.getUUID(), m);
            CompoundTag before = kept(p).copy();
            b.check(MailTaken.take(p, m.id(), 0, 5).getCount() == 5, "prise refusée");
            // Fichier du joueur plus vieux : les diamants ne sont ni sur lui ni dans la boîte, ils reviennent par courrier.
            p.getPersistentData().put(Player.PERSISTED_NBT_TAG, before);
            MailTaken.reconcile(p);
            b.check(inBox(mail, p, Items.DIAMOND) == 5, "5 diamants à rendre, lus " + inBox(mail, p, Items.DIAMOND));
            MailTaken.reconcile(p);
            b.check(inBox(mail, p, Items.DIAMOND) == 5, "rendus une seule fois");
            // Boîte plus vieille : le joueur a déjà les émeraudes, la boîte aussi.
            CompoundTag mine = new CompoundTag();
            ListTag taken = new ListTag();
            taken.add(MailService.saveTaken(new MailService.Taken(mail.seq(p.getUUID()) + 1, m.id(), new ItemStack(Items.EMERALD, 3))));
            mine.put("Taken", taken);
            mine.putLong("Seq", mail.seq(p.getUUID()) + 1);
            kept(p).put("skyzer_mail_taken", mine);
            MailTaken.reconcile(p);
            b.check(inBox(mail, p, Items.EMERALD) == 0, "émeraudes doublées : " + inBox(mail, p, Items.EMERALD));
        }
        h.succeed();
    }

    private static int inBox(MailService mail, ServerPlayer p, Item item) {
        return mail.inbox(p.getUUID()).stream().flatMap(x -> x.items().stream()).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    @GameTest(template = "empty3x3x3", batch = "safety_cargaison")
    public static void uneCargaisonNEstNiDoubleeNiPerdue(GameTestHelper h) {
        try (Bench b = new Bench(h)) {
            ServerPlayer p = b.join("Carg");
            b.sell(OptionalLong.empty(), null);
            b.comptoir(10);
            ShippingTerminalBlockEntity be = b.shipping(p);
            be.insertDelivery(new ItemStack(Items.IRON_INGOT, 100));
            CompoundTag oldBlock = be.saveWithoutMetadata(), oldService = b.svc().save(new CompoundTag());
            b.check(be.shipBuffer().ok() && iron(be) == 0, "départ refusé");
            CompoundTag newBlock = be.saveWithoutMetadata(), newService = b.svc().save(new CompoundTag());

            be.load(oldBlock);
            MessengerService.load(newService).attach(b.server).reconcile(be);
            b.check(iron(be) == 0, "bloc plus vieux : les lingots sont partis, il en reste " + iron(be));

            be.load(newBlock);
            MessengerService.load(oldService).attach(b.server).reconcile(be);
            b.check(iron(be) == 100, "service plus vieux : les lingots reviennent, lus " + iron(be));

            be.load(newBlock);
            MessengerService.load(newService).attach(b.server).reconcile(be);
            b.check(iron(be) == 0, "fichiers d'accord : rien à faire");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "safety_livraison")
    public static void uneLivraisonNEstNiDoubleeNiPerdue(GameTestHelper h) {
        try (Bench b = new Bench(h)) {
            ServerPlayer p = b.join("Livr");
            b.sell(OptionalLong.empty(), null);
            b.comptoir(10);
            h.setBlock(AT, MessengerContent.ORDER_TERMINAL.get().defaultBlockState());
            AbstractTerminalBlockEntity be = (AbstractTerminalBlockEntity) h.getBlockEntity(AT);
            be.setOwner(p);
            b.check(b.svc().placeOrder(be.terminalId(), p.getUUID(), List.of(new CartLine("fer", 40))).ok(), "commande refusée");
            CompoundTag oldBlock = be.saveWithoutMetadata(), oldService = b.svc().save(new CompoundTag());
            for (int i = 0; i < 4; i++) {
                b.svc().step(b.server, b.now() + i * 10_000L);
            }
            b.check(iron(be) == 40, "livraison attendue, lus " + iron(be));
            CompoundTag newBlock = be.saveWithoutMetadata(), newService = b.svc().save(new CompoundTag());

            be.load(oldBlock);
            MessengerService.load(newService).attach(b.server).reconcile(be);
            b.check(iron(be) == 40, "bloc plus vieux : la livraison est refaite, lus " + iron(be));

            be.load(newBlock);
            MessengerService.load(oldService).attach(b.server).reconcile(be);
            b.check(iron(be) == 0, "service plus vieux : le Messager livrera encore, lus " + iron(be));
        }
        h.succeed();
    }

    // --- Comptoir ---

    @GameTest(template = "empty3x3x3", batch = "safety_stock")
    public static void leStockRevientSansDepasserLeCatalogue(GameTestHelper h) {
        try (Bench b = new Bench(h)) {
            ServerPlayer p = b.join("Stoc");
            b.sell(OptionalLong.of(100), null);
            Article fer = b.shop().catalog().article("fer").orElseThrow();
            b.shop().setStock("fer", OptionalLong.of(10));
            b.shop().restock(1);
            b.check(b.shop().remainingStock(fer).orElse(-1) == 30, "20 % par jour : " + b.shop().remainingStock(fer));
            b.shop().sell(p.getUUID(), List.of(new ItemStack(Items.IRON_INGOT, 20)), b.now(), OrderChannel.COMPTOIR);
            b.check(b.shop().remainingStock(fer).orElse(-1) == 40, "la moitié des ventes revient : " + b.shop().remainingStock(fer));
            b.shop().restock(30);
            b.check(b.shop().remainingStock(fer).orElse(-1) == 100, "jamais plus que le catalogue : " + b.shop().remainingStock(fer));
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "safety_limite")
    public static void laLimiteDeVenteDuJourArreteLeSurplus(GameTestHelper h) {
        try (Bench b = new Bench(h)) {
            ServerPlayer p = b.join("Limi"), q = b.join("Limj");
            b.sell(OptionalLong.empty(), new ArticleMarket(OptionalLong.empty(), OptionalInt.empty(), OptionalInt.empty(), false,
                    OptionalInt.empty(), OptionalInt.of(10)));
            List<ItemStack> goods = List.of(new ItemStack(Items.IRON_INGOT, 15));
            SaleResult told = b.shop().estimate(p.getUUID(), goods, b.now());
            SaleResult r = b.shop().sell(p.getUUID(), goods, b.now(), OrderChannel.COMPTOIR);
            b.check(r.creditedCents() == 1200 && r.limited() && r.rejected().stream().mapToInt(ItemStack::getCount).sum() == 5, "10 vendus, 5 rendus : " + r);
            b.check(told.creditedCents() == r.creditedCents(), "le devis dit " + told.creditedCents());
            b.check(b.shop().sell(p.getUUID(), goods, b.now(), OrderChannel.COMPTOIR).sold().isEmpty(), "limite du jour atteinte");
            b.check(b.shop().sell(q.getUUID(), goods, b.now(), OrderChannel.COMPTOIR).creditedCents() == 1200, "la limite est par joueur");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "safety_perte")
    public static void leTerminalAutomatiqueNePartJamaisAPerte(GameTestHelper h) {
        try (Bench b = new Bench(h)) {
            ServerPlayer p = b.join("Auto");
            b.sell(OptionalLong.empty(), new ArticleMarket(OptionalLong.empty(), OptionalInt.empty(), OptionalInt.empty(), false,
                    OptionalInt.empty(), OptionalInt.of(64)));
            b.comptoir(500);
            h.setBlock(AT, AutoContent.SHIPPING_TERMINAL.get().defaultBlockState());
            AutoShippingTerminalBlockEntity be = (AutoShippingTerminalBlockEntity) h.getBlockEntity(AT);
            be.setOwner(p);
            be.energy().setStored(20_000);
            long money = b.eco().balance(p.getUUID()), fee = b.svc().quoteFee(be.terminalId());
            b.check(fee > 0, "port attendu");
            be.insertDelivery(new ItemStack(Items.IRON_INGOT, (int) Math.max(1, fee / 120)));
            b.check(!be.shipNow("essai").ok() && be.status() == AutoStatus.BELOW_COST, "départ à perte : " + be.status());
            b.check(b.eco().balance(p.getUUID()) == money, "port débité");
            be.insertDelivery(new ItemStack(Items.IRON_INGOT, 200));
            b.check(be.shipNow("essai").ok(), "départ refusé : " + be.status());
            int left = iron(be);
            be.shipNow("essai");
            b.check(iron(be) == left && be.status() == AutoStatus.DAILY_LIMIT, "ce qui vole compte dans la limite : " + be.status());
        }
        h.succeed();
    }

    // --- Étals, ordres, partage, staff ---

    @GameTest(template = "empty3x3x3", batch = "safety_etal")
    public static void lEtalRacheteSelonSonBudgetEtSonMaximum(GameTestHelper h) {
        try (Bench b = new Bench(h)) {
            ServerPlayer o = b.join("EtaO"), v = b.join("EtaV");
            h.setBlock(BELOW, Blocks.CHEST);
            h.setBlock(AT, ExchangeContent.STALL.get());
            StallBlockEntity be = (StallBlockEntity) h.getBlockEntity(AT);
            be.setOwner(o);
            be.link(Direction.DOWN);
            be.addOffer(new StallOffer(new ItemStack(Items.IRON_INGOT), false, 1, 100, OfferMode.BUY, 20, 0, 0));
            be.addOffer(new StallOffer(new ItemStack(Items.GOLD_INGOT), false, 1, 60_000, OfferMode.BUY));
            v.getInventory().add(new ItemStack(Items.IRON_INGOT, 64));
            v.getInventory().add(new ItemStack(Items.GOLD_INGOT, 4));
            b.check(StallTrading.sell(v, be, 0, 21, be.revision()) == StallTrading.Result.QUOTA, "plus que voulu");
            b.check(StallTrading.sell(v, be, 0, 15, be.revision()) == StallTrading.Result.OK, "rachat refusé");
            b.check(be.offers().get(0).left() == 5 && be.offers().get(0).doneItems() == 15, "reste : " + be.offers().get(0));
            b.check(StallTrading.sell(v, be, 1, 1, be.revision()) == StallTrading.Result.OK, "un lingot d'or tient dans le budget");
            b.check(StallTrading.sell(v, be, 1, 1, be.revision()) == StallTrading.Result.BUDGET, "budget du jour dépassé");
            b.check(be.spentToday() == 61_500 && be.deals().size() == 2, "dépensé " + be.spentToday());
            StallBlockEntity copy = new StallBlockEntity(be.getBlockPos(), be.getBlockState());
            copy.load(be.saveWithoutMetadata());
            b.check(copy.spentToday() == 61_500 && copy.deals().equals(be.deals()) && copy.offers().get(0).left() == 5, "sauvegarde");
            b.check(StallWebActions.state(o, be, null).getAsJsonArray("deals").size() == 2, "le propriétaire voit ses ventes");
            b.check(!StallWebActions.state(v, be, null).has("deals"), "pas les visiteurs");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "safety_ordres")
    public static void lesOrdresSeFiltrentEtLeStaffRembourse(GameTestHelper h) {
        try (Bench b = new Bench(h)) {
            ServerPlayer a = b.join("OrdA"), s = b.join("OrdS");
            long money = b.eco().balance(a.getUUID());
            b.check(OrderService.create(a, new ItemStack(Items.IRON_INGOT), false, 10, 100) == OrderService.Result.OK, "ordre refusé");
            b.check(OrderService.create(a, new ItemStack(Items.DIAMOND), false, 10, 100) == OrderService.Result.OK, "ordre refusé");
            s.getInventory().add(new ItemStack(Items.DIAMOND, 2));
            JsonObject in = new JsonObject();
            in.addProperty("can", true);
            var rows = OrderWebActions.state(s, in, null).getAsJsonArray("orders");
            b.check(!rows.isEmpty(), "l'ordre de diamants est à ma portée");
            rows.forEach(r -> b.check(r.getAsJsonObject().get("have").getAsLong() > 0, "ordre hors de portée : " + r));
            for (BuyOrder o : OrderData.get(b.server).all()) {
                if (o.buyer().equals(a.getUUID())) {
                    b.check(OrderService.cancelByStaff(b.server, o.id()), "annulation refusée");
                    b.check(!OrderService.cancelByStaff(b.server, o.id()), "remboursé deux fois");
                }
            }
            b.check(b.eco().balance(a.getUUID()) == money, "argent rendu : " + b.eco().balance(a.getUUID()));
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "safety_partage")
    public static void leTerminalPartageSOuvreALEquipageSeulement(GameTestHelper h) {
        try (Bench b = new Bench(h)) {
            ServerPlayer o = b.join("ParO"), m = b.join("ParM"), x = b.join("ParX");
            CrewService crews = CrewService.get(b.server);
            b.check(crews.found(o, "Partage " + b.suffix, "P" + b.suffix.substring(Math.max(0, b.suffix.length() - 3)), Crest.DEFAULT).ok(), "fondation");
            var id = crews.of(o.getUUID()).orElseThrow().id();
            b.check(crews.invite(o, m.getUUID(), m.getGameProfile().getName()).ok() && crews.join(m, id).ok(), "entrée");
            b.sell(OptionalLong.empty(), null);
            b.comptoir(10);
            ShippingTerminalBlockEntity be = b.shipping(o);
            b.check(!TerminalHandlers.mayUse(m, be), "fermé par défaut");
            be.setShared(true);
            b.check(!TerminalHandlers.mayUse(x, be), "jamais hors de l'Équipage");
            boolean right = fr.eriniumgroup.skyzer.crew.CrewIndex.can(m.getUUID(), fr.eriniumgroup.skyzer.crew.CrewRight.WITHDRAW);
            b.check(TerminalHandlers.mayUse(m, be) == right, "le droit de la caisse décide");
            long fee = b.svc().quoteFee(be.terminalId()), member = b.eco().balance(m.getUUID()), owner = b.eco().balance(o.getUUID());
            be.insertDelivery(new ItemStack(Items.IRON_INGOT, 64));
            b.check(be.shipBuffer(m.getUUID()).ok(), "envoi refusé");
            b.check(b.eco().balance(m.getUUID()) == member - fee && b.eco().balance(o.getUUID()) == owner, "chacun paie pour soi");
            var trip = b.svc().trips(m.getUUID(), b.now());
            b.check(trip.size() == 1 && b.svc().cancelTrip(trip.get(0).status().flightId()), "voyage introuvable");
            b.check(b.eco().balance(m.getUUID()) == member, "port rendu");
            b.check(inBox(MailService.get(b.server), m, Items.IRON_INGOT) == 64, "cargaison rendue par courrier");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "safety_achatannule")
    public static void unAchatAnnuleParLeStaffEstRembourse(GameTestHelper h) {
        try (Bench b = new Bench(h)) {
            ServerPlayer p = b.join("Annu");
            b.sell(OptionalLong.empty(), null);
            b.comptoir(5000);
            h.setBlock(AT, MessengerContent.ORDER_TERMINAL.get().defaultBlockState());
            AbstractTerminalBlockEntity be = (AbstractTerminalBlockEntity) h.getBlockEntity(AT);
            be.setOwner(p);
            long money = b.eco().balance(p.getUUID());
            b.check(b.svc().placeOrder(be.terminalId(), p.getUUID(), List.of(new CartLine("fer", 10))).ok(), "commande refusée");
            b.svc().step(b.server, b.now());
            var trip = b.svc().trips(p.getUUID(), b.now());
            b.check(trip.size() == 1 && b.svc().cancelTrip(trip.get(0).status().flightId()), "voyage introuvable");
            b.check(b.eco().balance(p.getUUID()) == money, "achat et port rendus : " + (b.eco().balance(p.getUUID()) - money));
            b.check(inBox(MailService.get(b.server), p, Items.IRON_INGOT) == 0 && iron(be) == 0, "ni objets");
        }
        h.succeed();
    }
}
