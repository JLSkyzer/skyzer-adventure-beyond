package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.messenger.OrderResult;
import fr.eriniumgroup.skyzer.messenger.ShipResult;
import fr.eriniumgroup.skyzer.messenger.TerminalKind;
import fr.eriniumgroup.skyzer.messenger.TerminalRef;
import fr.eriniumgroup.skyzer.messenger.flight.FlightPhase;
import fr.eriniumgroup.skyzer.messenger.flight.FlightSettings;
import fr.eriniumgroup.skyzer.messenger.net.FlightTrackSender;
import fr.eriniumgroup.skyzer.messenger.net.S2CFlightTracks;
import fr.eriniumgroup.skyzer.messenger.flight.FlightStatus;
import fr.eriniumgroup.skyzer.shop.CartLine;
import fr.eriniumgroup.skyzer.shop.OrderStatus;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.catalog.CatalogText;
import fr.eriniumgroup.skyzer.shop.catalog.ItemMatch;
import fr.eriniumgroup.skyzer.shop.catalog.ShopCatalog;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.world.ForgeChunkManager;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Messagers : vols simulés, files, redirection, remboursement, Relais postal (M4, tâche 8). Le temps est passé à la main à
 * {@code step} : les tests ne dépendent pas du rythme du serveur, et chacun s'exécute d'un seul bloc (aucune attente) dans
 * son propre lot, puis remet à zéro l'état partagé (registre des Comptoirs, terminaux, vols). Les terminaux sont posés à des
 * positions que personne ne charge : c'est tout l'objet des tests (aucun chunk forcé).
 */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MessengerGameTests {

    private static final long T0 = 1_000_000L;

    private MessengerGameTests() {}

    // --- aides ---

    private static void need(GameTestHelper h, boolean cond, String msg) {
        if (!cond) {
            h.fail(msg);
        }
    }

    private static Article fer() {
        return new Article("fer", BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT), Optional.empty(), ItemMatch.ID,
                OptionalLong.of(250), OptionalLong.of(120), OptionalLong.empty(), OptionalInt.empty(), Optional.empty(),
                "test", 0, CatalogText.of("fer", "fer"), CatalogText.EMPTY, false, false);
    }

    private static MinecraftServer server(GameTestHelper h) {
        return h.getLevel().getServer();
    }

    private static MessengerService svc(GameTestHelper h) {
        return MessengerService.get(server(h));
    }

    /** Catalogue d'essai, registre des Comptoirs vide, aucun terminal ni vol. */
    private static void setup(GameTestHelper h) {
        ShopService shop = ShopService.get(server(h));
        shop.resetStateForTests();
        shop.reloadFrom(new ShopCatalog(List.of(), List.of(fer())));
        for (GlobalPos g : shop.comptoirs()) {
            shop.unregisterComptoir(g);
        }
        svc(h).resetStateForTests();
    }

    private static void cleanup(GameTestHelper h) {
        ShopService shop = ShopService.get(server(h));
        for (GlobalPos g : shop.comptoirs()) {
            shop.unregisterComptoir(g);
        }
        svc(h).resetStateForTests();
    }

    private static GlobalPos at(GameTestHelper h, int x, int y, int z) {
        return GlobalPos.of(h.getLevel().dimension(), new BlockPos(x, y, z));
    }

    private static GlobalPos at(GameTestHelper h, net.minecraft.resources.ResourceKey<Level> dim, int x, int y, int z) {
        return GlobalPos.of(dim, new BlockPos(x, y, z));
    }

    private static TerminalRef terminal(GlobalPos pos, UUID owner, TerminalKind kind) {
        return new TerminalRef(UUID.randomUUID(), pos, owner, kind);
    }

    private static UUID funded(GameTestHelper h, long cents) {
        UUID u = UUID.randomUUID();
        EconomyService.get(server(h)).credit(u, cents, TxType.ADMIN, "test");
        return u;
    }

    private static long balance(GameTestHelper h, UUID u) {
        return EconomyService.get(server(h)).balance(u);
    }

    private static List<CartLine> fer(int n) {
        return List.of(new CartLine("fer", n));
    }

    private static int ironIn(List<ItemStack> l) {
        return l.stream().filter(s -> s.is(Items.IRON_INGOT)).mapToInt(ItemStack::getCount).sum();
    }

    private static List<FlightStatus> phase(List<FlightStatus> l, FlightPhase p) {
        return l.stream().filter(s -> s.phase() == p).toList();
    }

    // --- tests ---

    @GameTest(template = "empty3x3x3", batch = "messenger_commandea3000blocsrevientsanschunkforce")
    public static void commandeA3000BlocsRevientSansChunkForce(GameTestHelper h) {
        try {
            setup(h);
            ServerLevel level = h.getLevel();
            ShopService.get(server(h)).registerComptoir(at(h, 0, 64, 0));
            UUID owner = funded(h, 100_000);
            TerminalRef t = terminal(at(h, 3000, 64, 0), owner, TerminalKind.ORDER);
            svc(h).registerTerminal(t);
            OrderResult r = svc(h).placeOrder(t.id(), owner, fer(10));
            need(h, r.ok(), "commande refusée : " + r.message().getString());
            need(h, r.feeCents() == 400, "port attendu 400 (100 + 3000 × 10 / 100), lu " + r.feeCents());
            need(h, balance(h, owner) == 100_000 - 2500 - 400, "solde débité du prix et du port, lu " + balance(h, owner));
            svc(h).step(server(h), T0);
            need(h, !phase(svc(h).statusOf(t.id(), T0), FlightPhase.OUTBOUND).isEmpty(), "le vol devrait être à l'ALLER");
            svc(h).step(server(h), T0 + 6000);
            need(h, !phase(svc(h).statusOf(t.id(), T0 + 6000), FlightPhase.RETURN).isEmpty(), "le vol devrait être au RETOUR");
            svc(h).step(server(h), T0 + 12000);
            need(h, !phase(svc(h).statusOf(t.id(), T0 + 12000), FlightPhase.AWAITING_PICKUP).isEmpty(), "la livraison devrait attendre le tampon");
            List<ItemStack> got = svc(h).takePendingDelivery(t.id(), 100);
            need(h, ironIn(got) == 10, "10 lingots attendus, reçu " + ironIn(got));
            need(h, !level.hasChunk(3000 >> 4, 0), "le chunk du terminal ne doit pas avoir été chargé");
            need(h, !level.getForcedChunks().contains(net.minecraft.world.level.ChunkPos.asLong(3000 >> 4, 0)), "le chunk du terminal ne doit pas être forcé");
            need(h, !ForgeChunkManager.hasForcedChunks(level), "aucun ticket de chunk Forge ne doit exister");
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "messenger_statutallerpuisretourdecroissant")
    public static void statutAllerPuisRetourDecroissant(GameTestHelper h) {
        try {
            setup(h);
            GlobalPos comptoir = at(h, 0, 64, 0);
            ShopService.get(server(h)).registerComptoir(comptoir);
            UUID owner = funded(h, 100_000);
            TerminalRef t = terminal(at(h, 3000, 64, 0), owner, TerminalKind.ORDER);
            svc(h).registerTerminal(t);
            need(h, svc(h).placeOrder(t.id(), owner, fer(10)).ok(), "commande refusée");
            svc(h).step(server(h), T0);
            FlightStatus a1 = svc(h).statusOf(t.id(), T0 + 1000).get(0);
            FlightStatus a2 = svc(h).statusOf(t.id(), T0 + 3000).get(0);
            need(h, a1.phase() == FlightPhase.OUTBOUND && a2.phase() == FlightPhase.OUTBOUND, "ALLER attendu");
            need(h, a2.remainingBlocks() < a1.remainingBlocks() && a2.remainingTicks() < a1.remainingTicks(),
                    "distance et temps restants doivent décroître à l'aller");
            need(h, a1.targetComptoir() != null && a1.targetComptoir().equals(comptoir), "le Comptoir visé doit figurer au statut");
            need(h, ironIn(a1.cargo()) == 10, "la soute doit être listée");
            for (String p : a1.approxPos().split(", ")) {
                need(h, Integer.parseInt(p) % 16 == 0, "position arrondie à 16 blocs attendue, lue " + a1.approxPos());
            }
            svc(h).step(server(h), T0 + 7000);
            FlightStatus r1 = svc(h).statusOf(t.id(), T0 + 7000).get(0);
            FlightStatus r2 = svc(h).statusOf(t.id(), T0 + 9000).get(0);
            need(h, r1.phase() == FlightPhase.RETURN && r2.phase() == FlightPhase.RETURN, "RETOUR attendu");
            need(h, r2.remainingBlocks() < r1.remainingBlocks() && r2.remainingTicks() < r1.remainingTicks(),
                    "distance et temps restants doivent décroître au retour");
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "messenger_volsurvitaunrechargementdelasaveddata")
    public static void volSurvitAUnRechargementDeLaSavedData(GameTestHelper h) {
        try {
            setup(h);
            ShopService.get(server(h)).registerComptoir(at(h, 0, 64, 0));
            UUID owner = funded(h, 100_000);
            TerminalRef t = terminal(at(h, 3000, 64, 0), owner, TerminalKind.ORDER);
            svc(h).registerTerminal(t);
            need(h, svc(h).placeOrder(t.id(), owner, fer(10)).ok(), "commande refusée");
            need(h, svc(h).placeOrder(t.id(), owner, fer(5)).ok(), "seconde commande refusée");
            svc(h).step(server(h), T0);
            svc(h).step(server(h), T0 + 3000);
            CompoundTag saved = svc(h).save(new CompoundTag());
            MessengerService copy = MessengerService.load(saved).attach(server(h));
            need(h, copy.flightCount() == 1 && copy.queueSize(t.id()) == 1, "la copie doit garder 1 vol et 1 voyage en file");
            copy.step(server(h), T0 + 12000);
            copy.step(server(h), T0 + 24000);
            List<ItemStack> got = copy.takePendingDelivery(t.id(), 100);
            need(h, ironIn(got) == 15, "livraison identique attendue (15 lingots, ni perdus ni doublés), reçu " + ironIn(got));
            need(h, copy.flightCount() == 0 && copy.takePendingDelivery(t.id(), 100).isEmpty(), "rien ne doit rester");
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "messenger_commandeinterdimensionpluslongueetpluschere")
    public static void commandeInterDimensionPlusLongueEtPlusChere(GameTestHelper h) {
        try {
            setup(h);
            MinecraftServer s = server(h);
            ServerLevel nether = s.getLevel(Level.NETHER);
            need(h, nether != null && nether.dimensionType().coordinateScale() == 8.0, "le Nether (échelle 8) doit exister dans le serveur d'essai");
            ShopService.get(s).registerComptoir(at(h, 0, 64, 0));
            UUID owner = funded(h, 100_000);
            TerminalRef t = terminal(at(h, Level.NETHER, 100, 64, 0), owner, TerminalKind.ORDER);
            svc(h).registerTerminal(t);
            OrderResult r = svc(h).placeOrder(t.id(), owner, fer(10));
            need(h, r.ok(), "commande refusée : " + r.message().getString());
            need(h, r.feeCents() == 100 + 80 + 500, "port attendu 680 (100 + 80 + 500), lu " + r.feeCents());
            svc(h).step(s, T0);
            FlightStatus f = svc(h).statusOf(t.id(), T0).get(0);
            need(h, f.remainingTicks() == 3200, "durée de l'ALLER attendue 2000 + 1200 = 3200 ticks, lue " + f.remainingTicks());
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "messenger_unseulmessagerparterminallasecondecommandeattend")
    public static void unSeulMessagerParTerminalLaSecondeCommandeAttend(GameTestHelper h) {
        try {
            setup(h);
            ShopService.get(server(h)).registerComptoir(at(h, 0, 64, 0));
            UUID owner = funded(h, 100_000);
            TerminalRef t = terminal(at(h, 100, 64, 0), owner, TerminalKind.ORDER);
            svc(h).registerTerminal(t);
            need(h, svc(h).placeOrder(t.id(), owner, fer(1)).ok() && svc(h).placeOrder(t.id(), owner, fer(2)).ok(), "commandes refusées");
            need(h, phase(svc(h).statusOf(t.id(), T0), FlightPhase.QUEUED).size() == 2, "deux voyages en file avant le départ");
            svc(h).step(server(h), T0);
            List<FlightStatus> s1 = svc(h).statusOf(t.id(), T0);
            need(h, phase(s1, FlightPhase.OUTBOUND).size() == 1 && phase(s1, FlightPhase.QUEUED).size() == 1,
                    "1 vol à l'aller et 1 voyage en attente, lu " + s1.stream().map(FlightStatus::phase).toList());
            svc(h).step(server(h), T0 + 500);
            List<FlightStatus> s2 = svc(h).statusOf(t.id(), T0 + 500);
            need(h, phase(s2, FlightPhase.OUTBOUND).size() == 1 && phase(s2, FlightPhase.QUEUED).isEmpty(),
                    "la seconde commande part quand le Messager est revenu, lu " + s2.stream().map(FlightStatus::phase).toList());
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "messenger_grossecommandeenplusieursvoyages")
    public static void grosseCommandeEnPlusieursVoyages(GameTestHelper h) {
        try {
            setup(h);
            ShopService shop = ShopService.get(server(h));
            shop.registerComptoir(at(h, 0, 64, 0));
            UUID owner = funded(h, 1_000_000);
            TerminalRef t = terminal(at(h, 100, 64, 0), owner, TerminalKind.ORDER);
            svc(h).registerTerminal(t);
            OrderResult r = svc(h).placeOrder(t.id(), owner, fer(640));
            need(h, r.ok(), "commande refusée : " + r.message().getString());
            need(h, r.feeCents() == 110, "port attendu 110, lu " + r.feeCents());
            need(h, balance(h, owner) == 1_000_000 - 640L * 250 - 110, "solde débité une seule fois, lu " + balance(h, owner));
            need(h, svc(h).queueSize(t.id()) == 2, "640 lingots = 10 piles = 2 voyages (9 puis 1)");
            svc(h).step(server(h), T0);
            need(h, svc(h).flightCount() == 1 && svc(h).queueSize(t.id()) == 1, "un vol et un voyage en file");
            svc(h).step(server(h), T0 + 500);
            need(h, svc(h).pendingStacks(t.id()) == 9, "9 piles livrées par le premier voyage, lu " + svc(h).pendingStacks(t.id()));
            need(h, svc(h).flightCount() == 1, "le second voyage part au retour du premier");
            svc(h).step(server(h), T0 + 1000);
            need(h, svc(h).flightCount() == 0 && svc(h).pendingStacks(t.id()) == 10, "10 piles au total");
            need(h, ironIn(svc(h).takePendingDelivery(t.id(), 100)) == 640, "640 lingots attendus, ni plus ni moins");
            OrderStatus status = shop.orders(owner, 0).get(0).status();
            need(h, status == OrderStatus.DELIVERED, "statut final DELIVERED attendu, lu " + status);
            need(h, balance(h, owner) == 1_000_000 - 640L * 250 - 110, "aucun débit ni crédit en plus");
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "messenger_comptoirretireredirigelevol")
    public static void comptoirRetireRedirigeLeVol(GameTestHelper h) {
        try {
            setup(h);
            ShopService shop = ShopService.get(server(h));
            GlobalPos a = at(h, 0, 64, 0);
            GlobalPos b = at(h, 5000, 64, 0);
            shop.registerComptoir(a);
            shop.registerComptoir(b);
            UUID owner = funded(h, 100_000);
            TerminalRef t = terminal(at(h, 100, 64, 0), owner, TerminalKind.ORDER);
            svc(h).registerTerminal(t);
            need(h, svc(h).placeOrder(t.id(), owner, fer(10)).ok(), "commande refusée");
            long afterOrder = balance(h, owner);
            svc(h).step(server(h), T0);
            need(h, a.equals(svc(h).statusOf(t.id(), T0).get(0).targetComptoir()), "le Comptoir le plus proche doit être visé d'abord");
            shop.unregisterComptoir(a);
            svc(h).step(server(h), T0 + 20);
            FlightStatus f = svc(h).statusOf(t.id(), T0 + 20).get(0);
            need(h, b.equals(f.targetComptoir()), "le vol doit être redirigé vers l'autre Comptoir");
            need(h, f.phase() == FlightPhase.OUTBOUND, "le vol continue à l'aller");
            need(h, balance(h, owner) == afterOrder, "aucun frais en plus à la redirection");
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "messenger_derniercomptoirretirerembourse")
    public static void dernierComptoirRetireRembourse(GameTestHelper h) {
        try {
            setup(h);
            ShopService shop = ShopService.get(server(h));
            GlobalPos a = at(h, 0, 64, 0);
            shop.registerComptoir(a);
            UUID owner = funded(h, 100_000);
            TerminalRef t = terminal(at(h, 100, 64, 0), owner, TerminalKind.ORDER);
            svc(h).registerTerminal(t);
            need(h, svc(h).placeOrder(t.id(), owner, fer(10)).ok(), "commande refusée");
            svc(h).step(server(h), T0);
            shop.unregisterComptoir(a);
            svc(h).step(server(h), T0 + 20);
            need(h, balance(h, owner) == 100_000, "prix et port doivent être rendus, solde lu " + balance(h, owner));
            need(h, shop.orders(owner, 0).get(0).status() == OrderStatus.REFUNDED, "statut REFUNDED attendu");
            need(h, svc(h).statusOf(t.id(), T0 + 20).get(0).phase() == FlightPhase.RETURN, "le Messager rentre à vide");
            svc(h).step(server(h), T0 + 1000);
            need(h, svc(h).flightCount() == 0 && svc(h).pendingStacks(t.id()) == 0, "rien à livrer au retour");
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "messenger_terminaldisparuenvoieaurelaispostal")
    public static void terminalDisparuEnvoieAuRelaisPostal(GameTestHelper h) {
        try {
            setup(h);
            ShopService.get(server(h)).registerComptoir(at(h, 0, 64, 0));
            UUID buyer = funded(h, 100_000);
            TerminalRef t = terminal(at(h, 100, 64, 0), UUID.randomUUID(), TerminalKind.ORDER);
            svc(h).registerTerminal(t);
            need(h, svc(h).placeOrder(t.id(), buyer, fer(10)).ok(), "commande refusée");
            svc(h).step(server(h), T0);
            svc(h).step(server(h), T0 + 300);
            need(h, phase(svc(h).statusOf(t.id(), T0 + 300), FlightPhase.RETURN).size() == 1, "le vol devrait être au RETOUR");
            svc(h).markTerminalRemoved(t.id());
            svc(h).step(server(h), T0 + 600);
            List<Mail> inbox = MailService.get(server(h)).inbox(buyer);
            need(h, inbox.size() == 1 && inbox.get(0).kind() == MailKind.TERMINAL_LOST, "un courrier TERMINAL_LOST attendu, reçu " + inbox.size());
            need(h, ironIn(inbox.get(0).items()) == 10, "le courrier doit contenir les 10 lingots");
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "messenger_ventecrediteaarriveeaucomptoir")
    public static void venteCrediteALArriveeAuComptoir(GameTestHelper h) {
        try {
            setup(h);
            ShopService.get(server(h)).registerComptoir(at(h, 0, 64, 0));
            UUID owner = funded(h, 100_000);
            TerminalRef t = terminal(at(h, 100, 64, 0), owner, TerminalKind.SHIPPING);
            svc(h).registerTerminal(t);
            ShipResult r = svc(h).ship(t.id(), owner, List.of(new ItemStack(Items.IRON_INGOT, 10)));
            need(h, r.ok(), "expédition refusée : " + r.message().getString());
            need(h, r.feeCents() == 110, "frais attendus 110, lus " + r.feeCents());
            long afterShip = balance(h, owner);
            need(h, afterShip == 100_000 - 110, "les frais sont débités au départ, solde lu " + afterShip);
            svc(h).step(server(h), T0);
            svc(h).step(server(h), T0 + 249);
            need(h, balance(h, owner) == afterShip, "rien n'est crédité avant l'arrivée au Comptoir");
            svc(h).step(server(h), T0 + 250);
            need(h, balance(h, owner) == afterShip + 1200, "10 × 120 crédités à l'arrivée, solde lu " + balance(h, owner));
            svc(h).step(server(h), T0 + 500);
            need(h, svc(h).flightCount() == 0 && svc(h).pendingStacks(t.id()) == 0, "rien à rapporter après la vente");
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "messenger_livraisonattendlechargementduterminal")
    public static void livraisonAttendLeChargementDuTerminal(GameTestHelper h) {
        try {
            setup(h);
            ShopService.get(server(h)).registerComptoir(at(h, 0, 64, 0));
            UUID owner = funded(h, 100_000);
            TerminalRef t = terminal(at(h, 3000, 64, 0), owner, TerminalKind.ORDER);
            svc(h).registerTerminal(t);
            need(h, svc(h).placeOrder(t.id(), owner, fer(10)).ok(), "commande refusée");
            svc(h).step(server(h), T0);
            svc(h).step(server(h), T0 + 6000);
            svc(h).step(server(h), T0 + 12000);
            svc(h).step(server(h), T0 + 12020);
            need(h, svc(h).pendingStacks(t.id()) == 1, "la livraison doit attendre dans la SavedData");
            need(h, !h.getLevel().hasChunk(3000 >> 4, 0), "attendre un terminal ne doit jamais charger son chunk");
            need(h, shopStatus(h, owner) == OrderStatus.AWAITING_PICKUP, "statut AWAITING_PICKUP attendu, lu " + shopStatus(h, owner));
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    private static OrderStatus shopStatus(GameTestHelper h, UUID owner) {
        return ShopService.get(server(h)).orders(owner, 0).get(0).status();
    }

    @GameTest(template = "empty3x3x3", batch = "messenger_fileborneea16")
    public static void fileBorneeA16(GameTestHelper h) {
        try {
            setup(h);
            ShopService.get(server(h)).registerComptoir(at(h, 0, 64, 0));
            UUID owner = funded(h, 1_000_000);
            TerminalRef t = terminal(at(h, 100, 64, 0), owner, TerminalKind.ORDER);
            svc(h).registerTerminal(t);
            for (int i = 0; i < 16; i++) {
                need(h, svc(h).placeOrder(t.id(), owner, fer(1)).ok(), "la commande " + (i + 1) + " doit être acceptée");
            }
            long before = balance(h, owner);
            OrderResult r = svc(h).placeOrder(t.id(), owner, fer(1));
            need(h, !r.ok(), "la 17e commande doit être refusée");
            need(h, balance(h, owner) == before, "aucun débit pour une commande refusée");
            need(h, svc(h).queueSize(t.id()) == 16, "la file reste à 16");
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "messenger_flightsofnecomptequelesvolsenlair")
    public static void flightsOfNeCompteQueLesVolsEnLAir(GameTestHelper h) {
        try {
            setup(h);
            ShopService.get(server(h)).registerComptoir(at(h, 0, 64, 0));
            UUID a = funded(h, 1_000_000);
            UUID b = UUID.randomUUID();
            TerminalRef order = terminal(at(h, 100, 64, 0), a, TerminalKind.ORDER);
            TerminalRef ship = terminal(at(h, 0, 64, 100), a, TerminalKind.SHIPPING);
            svc(h).registerTerminal(order);
            svc(h).registerTerminal(ship);
            need(h, svc(h).placeOrder(order.id(), a, fer(1)).ok() && svc(h).placeOrder(order.id(), a, fer(2)).ok(), "commandes refusées");
            svc(h).step(server(h), T0);
            need(h, svc(h).flightsOf(a, T0).size() == 1, "un seul Messager en l'air (l'autre commande est en file), lu " + svc(h).flightsOf(a, T0).size());
            need(h, svc(h).ship(ship.id(), a, List.of(new ItemStack(Items.IRON_INGOT, 4))).ok(), "expédition refusée");
            svc(h).step(server(h), T0 + 1);
            need(h, svc(h).flightsOf(a, T0 + 1).size() == 2, "la vente compte aussi : 2 vols en l'air");
            need(h, svc(h).flightsOf(b, T0 + 1) != null && svc(h).flightsOf(b, T0 + 1).isEmpty(), "joueur sans vol : liste vide, jamais null");
            svc(h).step(server(h), T0 + 600);
            need(h, svc(h).flightsOf(a, T0 + 600).size() == 1, "la vente est rentrée, la seconde commande est partie : 1 vol, lu " + svc(h).flightsOf(a, T0 + 600).size());
            svc(h).step(server(h), T0 + 1200);
            need(h, svc(h).flightsOf(a, T0 + 1200).isEmpty(), "une livraison en attente de tampon n'est plus un vol en l'air");
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "messenger_lestrajectoiresnesontenvoyeesquauxjoueursproches")
    public static void lesTrajectoiresNeSontEnvoyeesQuAuxJoueursProches(GameTestHelper h) {
        ServerPlayer p = null;
        try {
            setup(h);
            FlightTrackSender.resetForTests();
            p = TestPlayers.join(h, "pisteur");
            BlockPos base = p.blockPosition();
            int by = base.getY();
            double radius = FlightSettings.fromConfig().trackRadius();
            ShopService shop = ShopService.get(server(h));
            UUID owner = funded(h, 10_000_000);

            // Vol A : passe à 100 blocs du joueur (rayon d'envoi 160 par défaut).
            shop.registerComptoir(at(h, base.getX() + 100, by, base.getZ() + 500));
            TerminalRef near = terminal(at(h, base.getX() + 100, by, base.getZ() - 500), owner, TerminalKind.ORDER);
            svc(h).registerTerminal(near);
            need(h, svc(h).placeOrder(near.id(), owner, fer(1)).ok(), "commande A refusée");
            need(h, FlightTrackSender.diffFor(p, svc(h).airLegs(), radius, T0) == null, "rien en l'air avant le départ : aucun paquet");
            svc(h).step(server(h), T0);
            S2CFlightTracks first = FlightTrackSender.diffFor(p, svc(h).airLegs(), radius, T0);
            need(h, first != null && first.added().size() == 1 && first.removed().isEmpty(),
                    "un Track attendu pour le vol proche, lu " + (first == null ? "aucun paquet" : first.added().size()));
            need(h, FlightTrackSender.diffFor(p, svc(h).airLegs(), radius, T0 + 40) == null, "second envoi sans changement : aucun paquet");

            // Vol B : à 1 000 blocs du joueur, hors du rayon.
            shop.registerComptoir(at(h, base.getX() + 1000, by, base.getZ() + 500));
            TerminalRef far = terminal(at(h, base.getX() + 1000, by, base.getZ() - 500), owner, TerminalKind.ORDER);
            svc(h).registerTerminal(far);
            need(h, svc(h).placeOrder(far.id(), owner, fer(1)).ok(), "commande B refusée");
            svc(h).step(server(h), T0 + 1);
            need(h, svc(h).airLegs().size() == 2, "deux vols en l'air, lu " + svc(h).airLegs().size());
            need(h, FlightTrackSender.diffFor(p, svc(h).airLegs(), radius, T0 + 80) == null, "le vol lointain n'est pas envoyé");

            // Le vol proche disparaît : le client est prévenu une fois.
            svc(h).step(server(h), T0 + 20_000);
            S2CFlightTracks gone = FlightTrackSender.diffFor(p, svc(h).airLegs(), radius, T0 + 20_000);
            need(h, gone != null && gone.added().isEmpty() && gone.removed().size() == 1, "un retrait attendu pour le vol terminé");
            need(h, FlightTrackSender.diffFor(p, svc(h).airLegs(), radius, T0 + 20_040) == null, "retrait déjà notifié : aucun paquet");
            h.succeed();
        } finally {
            if (p != null) {
                TestPlayers.leave(p);
            }
            FlightTrackSender.resetForTests();
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "messenger_commandechunksrepondaucun")
    public static void commandeChunksRepondAucun(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        try {
            setup(h);
            MinecraftServer server = server(h);
            ShopService.get(server).registerComptoir(at(h, 0, 64, 0));
            UUID owner = funded(h, 100_000);
            TerminalRef t = terminal(at(h, 3000, 64, 0), owner, TerminalKind.ORDER);
            svc(h).registerTerminal(t);
            need(h, svc(h).placeOrder(t.id(), owner, fer(10)).ok(), "commande refusée");
            svc(h).step(server, T0);
            need(h, svc(h).flightCount() == 1, "un vol en cours");
            if (level.getForcedChunks().isEmpty()) { // l'infrastructure des GameTests force elle-même des chunks : la réponse « none » ne se teste que s'il n'y en a aucun
                need(h, runChunks(server).equals("skyzer_beyond.messenger.chunks.none"), "aucun chunk forcé : réponse « none » attendue");
            }
            level.setChunkForced(0, 0, true);
            String forced = runChunks(server);
            need(h, forced.equals("skyzer_beyond.messenger.chunks.forced"), "un chunk forcé doit être signalé, lu " + forced);
            h.succeed();
        } finally {
            level.setChunkForced(0, 0, false);
            cleanup(h);
        }
    }

    /** Exécute {@code /skz messenger chunks} avec une source qui enregistre sa première réponse ; rend sa clé de traduction. */
    private static String runChunks(MinecraftServer server) {
        List<Component> out = new ArrayList<>();
        CommandSource sink = new CommandSource() {
            @Override
            public void sendSystemMessage(Component c) {
                out.add(c);
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        CommandSourceStack src = server.createCommandSourceStack().withSource(sink);
        server.getCommands().performPrefixedCommand(src, "skz messenger chunks");
        if (out.isEmpty() || !(out.get(0).getContents() instanceof TranslatableContents tc)) {
            return "<aucune réponse>";
        }
        return tc.getKey();
    }
}
