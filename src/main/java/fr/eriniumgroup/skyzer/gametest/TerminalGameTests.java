package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.messenger.MessengerContent;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.messenger.TerminalKind;
import fr.eriniumgroup.skyzer.messenger.terminal.AbstractTerminalBlockEntity;
import fr.eriniumgroup.skyzer.messenger.terminal.OrderTerminalBlockEntity;
import fr.eriniumgroup.skyzer.messenger.terminal.ShippingTerminalBlockEntity;
import fr.eriniumgroup.skyzer.messenger.terminal.TerminalHandlers;
import fr.eriniumgroup.skyzer.messenger.terminal.TerminalMenu;
import fr.eriniumgroup.skyzer.messenger.terminal.TerminalStatusJson;
import fr.eriniumgroup.skyzer.shop.CartLine;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.catalog.CatalogText;
import fr.eriniumgroup.skyzer.shop.catalog.ItemMatch;
import fr.eriniumgroup.skyzer.shop.catalog.ShopCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Terminaux de commande et d'expédition (M4, tâche 9) : inscription au service, identifiant conservé par l'objet, tampon,
 * filtre de l'expédition, droits d'usage, livraison dans le tampon, statut. Chaque test a son lot (état partagé : registre
 * des Comptoirs, terminaux et vols du service) et remet cet état à zéro dans {@code finally}.
 */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TerminalGameTests {

    private static final long T0 = 1_000_000L;
    private static final BlockPos AT = new BlockPos(1, 1, 1);

    private TerminalGameTests() {}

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
        TerminalHandlers.resetForTests();
    }

    private static <T extends AbstractTerminalBlockEntity> T terminalAt(GameTestHelper h, BlockPos rel, Class<T> type) {
        var be = h.getLevel().getBlockEntity(h.absolutePos(rel));
        need(h, type.isInstance(be), "entité attendue " + type.getSimpleName() + " en " + rel + ", lue " + be);
        return type.cast(be);
    }

    private static String suffix() {
        return Integer.toString(new java.util.Random().nextInt(100000), 36);
    }

    @GameTest(template = "empty3x3x3", batch = "terminal_inscritalaposeretireaudemontage")
    public static void terminalEstInscritALaPoseEtRetireAuDemontage(GameTestHelper h) {
        try {
            setup(h);
            h.setBlock(AT, MessengerContent.ORDER_TERMINAL.get().defaultBlockState());
            OrderTerminalBlockEntity be = terminalAt(h, AT, OrderTerminalBlockEntity.class);
            Optional<fr.eriniumgroup.skyzer.messenger.TerminalRef> ref = svc(h).terminal(be.terminalId());
            need(h, ref.isPresent(), "le terminal posé doit être inscrit au service");
            need(h, ref.get().kind() == TerminalKind.ORDER && ref.get().pos().pos().equals(h.absolutePos(AT)), "type et position inscrits");
            UUID id = be.terminalId();
            h.setBlock(AT, Blocks.AIR);
            need(h, svc(h).terminal(id).isEmpty(), "le terminal retiré doit disparaître du service");
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "terminal_identifiantconserve")
    public static void identifiantConserveQuandLObjetEstRepose(GameTestHelper h) {
        try {
            setup(h);
            h.setBlock(AT, MessengerContent.ORDER_TERMINAL.get().defaultBlockState());
            OrderTerminalBlockEntity a = terminalAt(h, AT, OrderTerminalBlockEntity.class);
            UUID id = a.terminalId();
            CompoundTag saved = a.saveWithoutMetadata();
            h.setBlock(AT, Blocks.AIR);
            BlockPos other = new BlockPos(2, 1, 2);
            h.setBlock(other, MessengerContent.ORDER_TERMINAL.get().defaultBlockState());
            OrderTerminalBlockEntity b = terminalAt(h, other, OrderTerminalBlockEntity.class);
            b.load(saved);
            need(h, b.terminalId().equals(id), "l'identifiant doit suivre les données de l'objet");
            need(h, svc(h).terminal(id).map(r -> r.pos().pos().equals(h.absolutePos(other))).orElse(false),
                    "le terminal reposé doit être inscrit à sa nouvelle position sous l'ancien identifiant");
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "terminal_livraisonentredanslutampon")
    public static void livraisonEntreDansLeTamponEtRendLeReste(GameTestHelper h) {
        try {
            setup(h);
            h.setBlock(AT, MessengerContent.ORDER_TERMINAL.get().defaultBlockState());
            OrderTerminalBlockEntity be = terminalAt(h, AT, OrderTerminalBlockEntity.class);
            need(h, be.insertDelivery(new ItemStack(Items.IRON_INGOT, 100)).isEmpty(), "100 lingots tiennent dans 18 cases");
            need(h, be.insertDelivery(new ItemStack(Items.IRON_INGOT, 30)).isEmpty(), "ils fusionnent avec les piles existantes");
            int total = 0;
            for (int i = 0; i < be.buffer().getSlots(); i++) {
                total += be.buffer().getStackInSlot(i).getCount();
            }
            need(h, total == 130, "130 lingots attendus au tampon, lus " + total);
            ItemStack rest = be.insertDelivery(new ItemStack(Items.DIAMOND_SWORD, 1));
            need(h, rest.isEmpty(), "une épée prend une case libre");
            for (int i = 0; i < be.buffer().getSlots(); i++) {
                if (be.buffer().getStackInSlot(i).isEmpty()) {
                    be.buffer().setStackInSlot(i, new ItemStack(Items.DIRT, 64));
                }
            }
            ItemStack left = be.insertDelivery(new ItemStack(Items.GOLD_INGOT, 5));
            need(h, left.getCount() == 5, "tampon plein : tout le reste doit être rendu, rendu " + left.getCount());
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "terminal_expeditionnacceptequecequelecomptoirrachete")
    public static void expeditionNAccepteQueCeQueLeComptoirRachete(GameTestHelper h) {
        try {
            setup(h);
            h.setBlock(AT, MessengerContent.SHIPPING_TERMINAL.get().defaultBlockState());
            ShippingTerminalBlockEntity be = terminalAt(h, AT, ShippingTerminalBlockEntity.class);
            need(h, be.buffer().isItemValid(0, new ItemStack(Items.IRON_INGOT)), "le fer est racheté : accepté");
            need(h, !be.buffer().isItemValid(0, new ItemStack(Items.DIRT)), "la terre n'est pas rachetée : refusée");
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "terminal_droitsdusage")
    public static void seulLeProprietaireUtiliseSonTerminalEtLePublicEstOuvertATous(GameTestHelper h) {
        ServerPlayer owner = null, other = null;
        try {
            setup(h);
            owner = TestPlayers.join(h, "TrmA" + suffix());
            other = TestPlayers.join(h, "TrmB" + suffix());
            h.setBlock(AT, MessengerContent.ORDER_TERMINAL.get().defaultBlockState());
            OrderTerminalBlockEntity be = terminalAt(h, AT, OrderTerminalBlockEntity.class);
            need(h, be.isPublic() && TerminalHandlers.mayUse(other, be), "sans propriétaire : public, ouvert à tous");
            be.setOwner(owner);
            need(h, TerminalHandlers.mayUse(owner, be), "le propriétaire doit pouvoir l'utiliser");
            need(h, !TerminalHandlers.mayUse(other, be), "un autre joueur ne doit pas l'utiliser");
            h.setBlock(AT, MessengerContent.SHIPPING_TERMINAL.get().defaultBlockState());
            ShippingTerminalBlockEntity ship = terminalAt(h, AT, ShippingTerminalBlockEntity.class);
            need(h, !TerminalHandlers.mayUse(other, ship), "un terminal d'expédition sans propriétaire n'est à personne");
            h.succeed();
        } finally {
            if (owner != null) {
                TestPlayers.leave(owner);
            }
            if (other != null) {
                TestPlayers.leave(other);
            }
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "terminal_publicsansproprietaire")
    public static void unObjetPublicPoseParUnJoueurResteSansProprietaire(GameTestHelper h) {
        try {
            setup(h);
            h.setBlock(AT, MessengerContent.ORDER_TERMINAL.get().defaultBlockState());
            OrderTerminalBlockEntity be = terminalAt(h, AT, OrderTerminalBlockEntity.class);
            CompoundTag tag = new CompoundTag();
            tag.putBoolean("Public", true);
            be.load(tag);
            need(h, be.publicFlag() && be.isPublic(), "BlockEntityTag.Public = 1 doit donner un terminal public");
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "terminal_livraisonarriveautampon")
    public static void lAchatArriveDansLeTamponDuTerminalPose(GameTestHelper h) {
        try {
            setup(h);
            ShopService.get(server(h)).registerComptoir(GlobalPos.of(h.getLevel().dimension(), new BlockPos(0, 64, 0)));
            UUID owner = UUID.randomUUID();
            EconomyService.get(server(h)).credit(owner, 100_000, TxType.ADMIN, "test");
            h.setBlock(AT, MessengerContent.ORDER_TERMINAL.get().defaultBlockState());
            OrderTerminalBlockEntity be = terminalAt(h, AT, OrderTerminalBlockEntity.class);
            // Propriétaire fictif : l'inscription suit setOwner ; on réinscrit à la main avec ce propriétaire.
            svc(h).registerTerminal(new fr.eriniumgroup.skyzer.messenger.TerminalRef(be.terminalId(),
                    GlobalPos.of(h.getLevel().dimension(), h.absolutePos(AT)), owner, TerminalKind.ORDER));
            need(h, svc(h).placeOrder(be.terminalId(), owner, List.of(new CartLine("fer", 10))).ok(), "commande refusée");
            svc(h).step(server(h), T0);
            svc(h).step(server(h), T0 + 7000);
            svc(h).step(server(h), T0 + 14000);
            int iron = 0;
            for (int i = 0; i < be.buffer().getSlots(); i++) {
                ItemStack s = be.buffer().getStackInSlot(i);
                if (s.is(Items.IRON_INGOT)) {
                    iron += s.getCount();
                }
            }
            need(h, iron == 10, "10 lingots attendus au tampon, lus " + iron);
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "terminal_statutjson")
    public static void leStatutListeLesVolsSansPositionExacte(GameTestHelper h) {
        try {
            setup(h);
            ShopService.get(server(h)).registerComptoir(GlobalPos.of(h.getLevel().dimension(), new BlockPos(0, 64, 0)));
            UUID owner = UUID.randomUUID();
            EconomyService.get(server(h)).credit(owner, 100_000, TxType.ADMIN, "test");
            h.setBlock(AT, MessengerContent.ORDER_TERMINAL.get().defaultBlockState());
            OrderTerminalBlockEntity be = terminalAt(h, AT, OrderTerminalBlockEntity.class);
            svc(h).registerTerminal(new fr.eriniumgroup.skyzer.messenger.TerminalRef(be.terminalId(),
                    GlobalPos.of(h.getLevel().dimension(), h.absolutePos(AT)), owner, TerminalKind.ORDER));
            need(h, svc(h).placeOrder(be.terminalId(), owner, List.of(new CartLine("fer", 3))).ok(), "commande refusée");
            var queued = TerminalStatusJson.build(server(h), be.terminalId());
            need(h, queued.getAsJsonArray("flights").size() == 1
                    && "queued".equals(queued.getAsJsonArray("flights").get(0).getAsJsonObject().get("phase").getAsString()),
                    "une commande en file doit apparaître en phase queued : " + queued);
            need(h, queued.get("fee").getAsLong() >= 0, "les frais doivent figurer au statut");
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "terminal_menuzones")
    public static void leMenuDuTerminalPublicNAPasDeTampon(GameTestHelper h) {
        ServerPlayer p = null;
        try {
            setup(h);
            p = TestPlayers.join(h, "TrmM" + suffix());
            BlockPos abs = h.absolutePos(AT);
            TerminalMenu pub = new TerminalMenu(1, p.getInventory(), abs, false, false, null);
            TerminalMenu own = new TerminalMenu(2, p.getInventory(), abs, true, true, null);
            need(h, pub.zones().stream().noneMatch(z -> z.id().equals("buffer")), "un terminal public n'a pas de zone de tampon");
            need(h, own.zones().stream().anyMatch(z -> z.id().equals("buffer")), "un terminal à propriétaire a sa zone de tampon");
            need(h, pub.slots.size() == 36 && own.slots.size() == 36 + 18 + 4, "36 cases sans tampon, 58 avec (tampon et améliorations)");
            h.succeed();
        } finally {
            if (p != null) {
                TestPlayers.leave(p);
            }
            cleanup(h);
        }
    }
}
