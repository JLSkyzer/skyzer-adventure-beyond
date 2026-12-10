package fr.eriniumgroup.skyzer.gametest.exchange;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.exchange.ExchangeContent;
import fr.eriniumgroup.skyzer.exchange.directory.StallDirectory;
import fr.eriniumgroup.skyzer.exchange.stall.OfferMode;
import fr.eriniumgroup.skyzer.exchange.stall.StallBlockEntity;
import fr.eriniumgroup.skyzer.exchange.stall.StallOffer;
import fr.eriniumgroup.skyzer.exchange.stall.StallTrading;
import fr.eriniumgroup.skyzer.exchange.stall.StallWebActions;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import fr.eriniumgroup.skyzer.protection.DismantlePacket;
import fr.eriniumgroup.skyzer.protection.zone.Zone;
import fr.eriniumgroup.skyzer.protection.zone.ZoneFlag;
import fr.eriniumgroup.skyzer.protection.zone.ZoneService;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.packet.C2SWebAction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Set;

import static fr.eriniumgroup.skyzer.gametest.exchange.Exchanges.count;
import static fr.eriniumgroup.skyzer.gametest.exchange.Exchanges.fund;
import static fr.eriniumgroup.skyzer.gametest.exchange.Exchanges.money;
import static fr.eriniumgroup.skyzer.gametest.exchange.Exchanges.need;

/**
 * Étals (§9.2), annuaire et protection du bloc. Le coffre est sous l'Étal : un voisin vertical est toujours dans le même
 * chunk, où que le banc d'essai pose la structure.
 */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StallGameTests {

    private static final BlockPos AT = new BlockPos(1, 2, 0);
    private static final BlockPos CHEST = new BlockPos(1, 1, 0);

    private StallGameTests() {}

    private record Shop(StallBlockEntity stall, ChestBlockEntity chest) {}

    private static Shop shop(GameTestHelper h, ServerPlayer owner, OfferMode mode, int stock) {
        h.setBlock(CHEST, Blocks.CHEST);
        h.setBlock(AT, ExchangeContent.STALL.get());
        StallBlockEntity be = (StallBlockEntity) h.getBlockEntity(AT);
        be.setOwner(owner);
        be.link(Direction.DOWN);
        ChestBlockEntity chest = (ChestBlockEntity) h.getBlockEntity(CHEST);
        if (stock > 0) {
            chest.setItem(0, new ItemStack(Items.IRON_INGOT, stock));
        }
        be.addOffer(new StallOffer(new ItemStack(Items.IRON_INGOT), false, 4, 100, mode));
        return new Shop(be, chest);
    }

    private static String dim(GameTestHelper h) {
        return h.getLevel().dimension().location().toString();
    }

    @GameTest(template = "empty3x3x3", batch = "m6stall1")
    public static void achatSurPlace(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "StlO1");
        ServerPlayer v = TestPlayers.join(h, "StlV1");
        fund(h, v, 1_000);
        Shop s = shop(h, o, OfferMode.SELL, 12);
        long owner = money(h, o), buyer = money(h, v);
        StallTrading.Result r = StallTrading.buy(v, s.stall(), 0, 2, s.stall().revision());
        need(h, r == StallTrading.Result.OK, "achat : " + r);
        need(h, count(v, Items.IRON_INGOT) == 8 && s.chest().getItem(0).getCount() == 4, "objets mal déplacés");
        need(h, money(h, o) == owner + 200 && money(h, v) == buyer - 200, "argent mal déplacé");
        need(h, StallTrading.buy(o, s.stall(), 0, 1, s.stall().revision()) == StallTrading.Result.OWN_STALL, "propre Étal");
        need(h, StallTrading.buy(v, s.stall(), 0, 1, s.stall().revision() - 1) == StallTrading.Result.CHANGED, "version");
        need(h, StallTrading.buy(v, s.stall(), 0, 0, s.stall().revision()) == StallTrading.Result.BAD_REQUEST, "zéro lot");
        need(h, StallTrading.buy(v, s.stall(), 0, 2, s.stall().revision()) == StallTrading.Result.NO_STOCK, "stock");
        TestPlayers.leave(o);
        TestPlayers.leave(v);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6stall2")
    public static void argentAuVendeurHorsLigne(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "StlO2");
        ServerPlayer v = TestPlayers.join(h, "StlV2");
        fund(h, v, 1_000);
        Shop s = shop(h, o, OfferMode.SELL, 12);
        long owner = money(h, o);
        TestPlayers.leave(o);
        need(h, StallTrading.buy(v, s.stall(), 0, 1, s.stall().revision()) == StallTrading.Result.OK, "achat refusé");
        need(h, money(h, o) == owner + 100, "vendeur hors ligne non payé");
        need(h, MailService.get(v.server).inbox(o.getUUID()).stream().anyMatch(m -> m.kind() == MailKind.SALE_NOTICE),
                "avis de vente absent");
        TestPlayers.leave(v);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6stall3")
    public static void stockVideEntreAffichageEtAchat(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "StlO3");
        ServerPlayer v = TestPlayers.join(h, "StlV3");
        fund(h, v, 1_000);
        Shop s = shop(h, o, OfferMode.SELL, 12);
        long revision = s.stall().revision();
        s.chest().setItem(0, ItemStack.EMPTY);
        long buyer = money(h, v);
        need(h, StallTrading.buy(v, s.stall(), 0, 1, revision) == StallTrading.Result.NO_STOCK, "achat sans stock");
        need(h, money(h, v) == buyer, "argent débité");
        TestPlayers.leave(o);
        TestPlayers.leave(v);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6stall4")
    public static void inventairePleinVersCourrier(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "StlO4");
        ServerPlayer v = TestPlayers.join(h, "StlV4");
        fund(h, v, 1_000);
        Shop s = shop(h, o, OfferMode.SELL, 12);
        for (int i = 0; i < 36; i++) {
            v.getInventory().items.set(i, new ItemStack(Items.STONE, 64));
        }
        need(h, StallTrading.buy(v, s.stall(), 0, 1, s.stall().revision()) == StallTrading.Result.OK, "achat refusé");
        need(h, MailService.get(v.server).inbox(v.getUUID()).stream().anyMatch(m -> m.kind() == MailKind.DELIVERY
                && m.items().stream().anyMatch(i -> i.is(Items.IRON_INGOT) && i.getCount() == 4)), "courrier absent");
        TestPlayers.leave(o);
        TestPlayers.leave(v);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6stall5")
    public static void rachat(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "StlO5");
        ServerPlayer v = TestPlayers.join(h, "StlV5");
        fund(h, o, 1_000);
        Shop s = shop(h, o, OfferMode.BUY, 0);
        v.getInventory().add(new ItemStack(Items.IRON_INGOT, 10));
        long owner = money(h, o), seller = money(h, v);
        StallTrading.Result r = StallTrading.sell(v, s.stall(), 0, 2, s.stall().revision());
        need(h, r == StallTrading.Result.OK, "rachat : " + r);
        need(h, count(v, Items.IRON_INGOT) == 2 && s.chest().getItem(0).getCount() == 8, "objets mal déplacés");
        need(h, money(h, o) == owner - 200 && money(h, v) == seller + 200, "argent mal déplacé");
        need(h, StallTrading.sell(v, s.stall(), 0, 1, s.stall().revision()) == StallTrading.Result.NO_ITEMS, "vide");
        TestPlayers.leave(o);
        TestPlayers.leave(v);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6stall6")
    public static void poseRefuseeEnZone(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "StlO6");
        BlockPos floor = new BlockPos(1, 1, 0);
        h.setBlock(floor, Blocks.STONE);
        BlockPos abs = h.absolutePos(AT);
        ZoneService zones = ZoneService.get(o.server);
        zones.put(new Zone("m6_essai", h.getLevel().dimension(), new BoundingBox(abs), Set.of(ZoneFlag.NO_ETAL)));
        ItemStack stack = new ItemStack(ExchangeContent.STALL_ITEM.get());
        o.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(Vec3.atCenterOf(h.absolutePos(floor)).add(0, 0.5, 0), Direction.UP,
                h.absolutePos(floor), false);
        stack.getItem().useOn(new net.minecraft.world.item.context.UseOnContext(o, InteractionHand.MAIN_HAND, hit));
        need(h, h.getBlockState(AT).isAir(), "Étal posé en zone");
        need(h, o.getMainHandItem().getCount() == 1, "objet consommé");
        zones.remove("m6_essai");
        stack.getItem().useOn(new net.minecraft.world.item.context.UseOnContext(o, InteractionHand.MAIN_HAND, hit));
        need(h, h.getBlockState(AT).is(ExchangeContent.STALL.get()), "Étal non posé hors zone");
        TestPlayers.leave(o);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6stall7")
    public static void fauxJoueurNAchetePas(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "StlO7");
        Shop s = shop(h, o, OfferMode.SELL, 12);
        var fake = FakePlayerFactory.getMinecraft(h.getLevel());
        need(h, StallTrading.buy(fake, s.stall(), 0, 1, s.stall().revision()) == StallTrading.Result.BAD_REQUEST,
                "faux joueur accepté");
        need(h, s.chest().getItem(0).getCount() == 12, "stock touché");
        TestPlayers.leave(o);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6stall8")
    public static void nonProprietaireNeConfigurePas(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "StlO8");
        ServerPlayer other = TestPlayers.join(h, "StlV8");
        Shop s = shop(h, o, OfferMode.SELL, 12);
        StallWebActions.open(other, s.stall());
        WebActionRouter.dispatch(other, new C2SWebAction("stall", "remove_offer",
                "{\"index\":0,\"rev\":" + s.stall().revision() + "}"));
        WebActionRouter.dispatch(other, new C2SWebAction("stall", "rename", "{\"name\":\"vol\"}"));
        need(h, s.stall().offers().size() == 1 && s.stall().name().isEmpty(), "réglages modifiés par un autre");
        TestPlayers.leave(o);
        TestPlayers.leave(other);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6stall9")
    public static void nomAvecScriptRestentTexte(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "StlO9");
        Shop s = shop(h, o, OfferMode.SELL, 12);
        StallWebActions.open(o, s.stall());
        WebActionRouter.dispatch(o, new C2SWebAction("stall", "rename", "{\"name\":\"<script>x()</script>\"}"));
        need(h, s.stall().name().equals("<script>x()</script>"), "nom : " + s.stall().name());
        var name = StallWebActions.state(o, s.stall(), null).getAsJsonObject("name");
        need(h, name.has("$text"), "nom transmis hors d'un texte : " + name);
        TestPlayers.leave(o);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6stall10")
    public static void unNouveauProprietaireNHeriteDeRien(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "StlO10");
        ServerPlayer other = TestPlayers.join(h, "StlV10");
        Shop s = shop(h, o, OfferMode.BUY, 0);
        s.stall().rename("Ancien");
        s.stall().setOwner(o);
        need(h, s.stall().offers().size() == 1, "offre perdue pour le même propriétaire");
        s.stall().setOwner(other);
        need(h, s.stall().offers().isEmpty() && s.stall().name().isEmpty(), "réglages hérités");
        TestPlayers.leave(o);
        TestPlayers.leave(other);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6stall11")
    public static void annuairePoseApparaitDemontageDisparait(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "StlO11");
        shop(h, o, OfferMode.SELL, 12);
        StallDirectory directory = StallDirectory.get(o.server);
        BlockPos abs = h.absolutePos(AT);
        var entry = directory.get(dim(h), abs);
        need(h, entry.isPresent() && entry.get().listings().get(0).stockLots() == 3, "annuaire : " + entry);
        h.setBlock(AT, Blocks.AIR);
        need(h, directory.get(dim(h), abs).isEmpty(), "entrée restée");
        TestPlayers.leave(o);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6stall12")
    public static void etalProtege(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "StlO12");
        ServerPlayer other = TestPlayers.join(h, "StlV12");
        shop(h, o, OfferMode.SELL, 12);
        var state = h.getBlockState(AT);
        need(h, state.getDestroySpeed(h.getLevel(), h.absolutePos(AT)) < 0, "cassable");
        need(h, state.getPistonPushReaction() == PushReaction.BLOCK, "poussable");
        need(h, state.getBlock().getExplosionResistance() > 1_000_000, "explosions");
        DismantlePacket.handle(new DismantlePacket(h.absolutePos(AT)), other);
        need(h, h.getBlockState(AT).is(ExchangeContent.STALL.get()), "démonté par un autre");
        DismantlePacket.handle(new DismantlePacket(h.absolutePos(AT)), o);
        need(h, h.getBlockState(AT).isAir(), "propriétaire refusé");
        TestPlayers.leave(o);
        TestPlayers.leave(other);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m6stall13")
    public static void spectateurEtMortNAchetentPas(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "StlO13");
        ServerPlayer v = TestPlayers.join(h, "StlV13");
        fund(h, v, 1_000);
        Shop s = shop(h, o, OfferMode.SELL, 12);
        long buyer = money(h, v);
        v.setGameMode(GameType.SPECTATOR);
        need(h, StallTrading.buy(v, s.stall(), 0, 1, s.stall().revision()) == StallTrading.Result.BAD_REQUEST,
                "spectateur accepté");
        v.setGameMode(GameType.SURVIVAL);
        v.setHealth(0);
        need(h, StallTrading.buy(v, s.stall(), 0, 1, s.stall().revision()) == StallTrading.Result.BAD_REQUEST,
                "mort accepté");
        need(h, money(h, v) == buyer && s.chest().getItem(0).getCount() == 12, "argent ou stock touché");
        TestPlayers.leave(o);
        TestPlayers.leave(v);
        h.succeed();
    }
}
