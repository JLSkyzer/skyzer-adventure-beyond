package fr.eriniumgroup.skyzer.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.shop.CartLine;
import fr.eriniumgroup.skyzer.shop.ShopCarts;
import fr.eriniumgroup.skyzer.shop.ShopContent;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.catalog.CatalogText;
import fr.eriniumgroup.skyzer.shop.catalog.ItemMatch;
import fr.eriniumgroup.skyzer.shop.catalog.ShopCatalog;
import fr.eriniumgroup.skyzer.shop.web.ComptoirHandlers;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebSessions;
import fr.eriniumgroup.skyzer.web.packet.C2SWebAction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

/** Écran du Comptoir : requêtes, panier serveur, paiement, vente (M4, tâche 6). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ComptoirUiGameTests {

    private static final BlockPos AT = new BlockPos(1, 1, 1);

    private ComptoirUiGameTests() {}

    private static Article fer(String id, long buy) {
        return new Article(id, BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT), Optional.empty(), ItemMatch.ID,
                OptionalLong.of(buy), OptionalLong.of(buy / 2), OptionalLong.empty(), OptionalInt.empty(), Optional.empty(),
                "test", 0, CatalogText.of(id, id), CatalogText.EMPTY, false, false);
    }

    private static void install(GameTestHelper h, int articles) {
        List<Article> list = new ArrayList<>();
        for (int i = 0; i < articles; i++) {
            list.add(fer(String.format("a%02d", i), 100 + i));
        }
        ShopService.get(h.getLevel().getServer()).reloadFrom(new ShopCatalog(List.of(), list));
    }

    /** Un joueur réel, un Comptoir posé, la session ouverte sur ce Comptoir. */
    private static ServerPlayer at(GameTestHelper h, String name, double dz) {
        h.setBlock(AT, ShopContent.COMPTOIR.get().defaultBlockState());
        ServerPlayer p = TestPlayers.join(h, name);
        BlockPos abs = h.absolutePos(AT);
        p.teleportTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5 + dz);
        WebSessions.open(p, "comptoir", abs);
        return p;
    }

    private static void act(ServerPlayer p, String action, String json) {
        WebActionRouter.dispatch(p, new C2SWebAction("comptoir", action, json));
    }

    @GameTest(template = "empty3x3x3", batch = "shopui_queryrenddouzearticlesetlenombredepages")
    public static void queryRendDouzeArticlesEtLeNombreDePages(GameTestHelper h) {
        install(h, 30);
        ServerPlayer p = at(h, "ComptoirQ", 1);
        JsonObject o = ComptoirHandlers.listState(p, new JsonObject());
        JsonObject list = o.getAsJsonObject("list");
        JsonArray items = list.getAsJsonArray("items");
        if (items.size() != 12 || list.get("pages").getAsInt() != 3 || list.get("total").getAsInt() != 30) {
            h.fail("page : " + items.size() + " articles, " + list.get("pages") + " pages, total " + list.get("total"));
        }
        JsonObject req = new JsonObject();
        req.addProperty("page", 2);
        if (ComptoirHandlers.listState(p, req).getAsJsonObject("list").getAsJsonArray("items").size() != 6) {
            h.fail("la dernière page doit contenir 6 articles");
        }
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "shopui_queryloinducomptoirestignore")
    public static void queryLoinDuComptoirEstIgnore(GameTestHelper h) {
        install(h, 3);
        ServerPlayer p = at(h, "ComptoirLoin", 40);
        ShopCarts.clear(p.getUUID());
        act(p, "cart_set", "{\"id\":\"a00\",\"count\":3}");
        if (!ShopCarts.get(p.getUUID()).isEmpty()) {
            h.fail("une action à plus de 8 blocs doit être ignorée");
        }
        p.teleportTo(h.absolutePos(AT).getX() + 0.5, h.absolutePos(AT).getY(), h.absolutePos(AT).getZ() + 1.5);
        act(p, "cart_set", "{\"id\":\"a00\",\"count\":3}");
        if (ShopCarts.get(p.getUUID()).size() != 1) {
            h.fail("proche du Comptoir, l'action doit passer");
        }
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "shopui_checkoututiliselepanierserveuretpaslapag")
    public static void checkoutUtiliseLePanierServeurEtPasLaPage(GameTestHelper h) {
        install(h, 3);
        ServerPlayer p = at(h, "ComptoirPaie", 1);
        EconomyService eco = EconomyService.get(h.getLevel().getServer());
        eco.credit(p.getUUID(), 100_000, TxType.ADMIN, "test");
        ShopCarts.clear(p.getUUID());
        act(p, "cart_set", "{\"id\":\"a00\",\"count\":2}");
        // la page tente d'imposer un prix et d'autres articles : le serveur n'en lit rien
        act(p, "checkout", "{\"price\":1,\"lines\":[{\"id\":\"a01\",\"count\":50}],\"count\":999}");
        long attendu = 100_000 - 2 * 100;
        if (eco.balance(p.getUUID()) != attendu) {
            h.fail("solde " + eco.balance(p.getUUID()) + " au lieu de " + attendu);
        }
        int fer = 0;
        for (ItemStack st : p.getInventory().items) {
            if (st.is(Items.IRON_INGOT)) {
                fer += st.getCount();
            }
        }
        if (fer != 2 || !ShopCarts.get(p.getUUID()).isEmpty()) {
            h.fail("lingots livrés : " + fer + ", panier vidé : " + ShopCarts.get(p.getUUID()).isEmpty());
        }
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "shopui_ventedepuislinventaireretireetcredite")
    public static void venteDepuisLInventaireRetireEtCredite(GameTestHelper h) {
        install(h, 1);
        ServerPlayer p = at(h, "ComptoirVend", 1);
        EconomyService eco = EconomyService.get(h.getLevel().getServer());
        long avant = eco.balance(p.getUUID());
        p.getInventory().items.set(0, new ItemStack(Items.IRON_INGOT, 10));
        act(p, "sell", "{\"lines\":[{\"id\":\"a00\",\"count\":4}]}");
        int restant = p.getInventory().items.get(0).getCount();
        long gain = eco.balance(p.getUUID()) - avant;
        if (restant != 6 || gain <= 0) {
            h.fail("restant " + restant + ", gain " + gain);
        }
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "shopui_unfauxjoueurnouvrepaslecomptoir")
    public static void unFauxJoueurNOuvrePasLeComptoir(GameTestHelper h) {
        install(h, 3);
        h.setBlock(AT, ShopContent.COMPTOIR.get().defaultBlockState());
        var fake = FakePlayerFactory.getMinecraft(h.getLevel());
        BlockPos abs = h.absolutePos(AT);
        fake.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 1.5);
        WebSessions.open(fake, "comptoir", abs);
        ShopCarts.clear(fake.getUUID());
        WebActionRouter.dispatch(fake, new C2SWebAction("comptoir", "cart_set", "{\"id\":\"a00\",\"count\":1}"));
        List<CartLine> cart = ShopCarts.get(fake.getUUID());
        if (!cart.isEmpty()) {
            h.fail("un faux joueur ne doit pas remplir un panier");
        }
        h.succeed();
    }
}
