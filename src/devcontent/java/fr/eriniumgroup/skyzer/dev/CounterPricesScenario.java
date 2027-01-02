package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.shop.ShopContent;
import fr.eriniumgroup.skyzer.shop.web.ComptoirHandlers;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;
import static fr.eriniumgroup.skyzer.dev.FilmKit.*;

/** Le Comptoir dont les deux prix bougent : l'achat monte, le panier suit, la revente perd toujours. */
final class CounterPricesScenario implements FilmScenario {

    private int number;

    @Override
    public String id() {
        return "comptoir-prix";
    }

    @Override
    public boolean titre() {
        return true;
    }

    @Override
    public boolean login() {
        return true;
    }

    private static void server(Minecraft mc, Consumer<ServerPlayer> r) {
        var srv = mc.getSingleplayerServer();
        srv.execute(() -> r.accept(srv.getPlayerList().getPlayers().get(0)));
    }

    private void step(List<FilmStep> s, String name, int hold, String... gestures) {
        faire(s, name, mc -> act(mc, gestures), hold);
        MenusScenario.photo(s, "film-" + id(), ++number, name.toLowerCase().replaceAll("[^a-zà-ÿ0-9]+", "-"));
    }

    @Override
    public List<FilmStep> steps() {
        List<FilmStep> s = new ArrayList<>();
        MenusScenario.arrive(s);
        souple(s, "Le Comptoir", mc -> server(mc, p -> {
            EconomyService.get(p.server).credit(p.getUUID(), 200_000, TxType.ADMIN, "film");
            var at = p.blockPosition().above(3);
            p.serverLevel().setBlockAndUpdate(at, ShopContent.COMPTOIR.get().defaultBlockState());
            ComptoirHandlers.open(p, at);
        }), FilmActions::painted, 20_000, 3000);
        step(s, "Le blé à son prix habituel", 2500, ".inp>>blé");
        step(s, "64 d'un coup : chacun coûte un peu plus que le précédent", 3000, ".chip::64");
        step(s, "Payé au prix affiché", 3000, ".go");
        step(s, "Le prix a monté", 3000, ".chip::64");
        step(s, "Encore 64", 3000, ".go");
        step(s, "Au panier", 2500, ".chip::16", "button::" + said("shop.ui.add_to_cart"));
        step(s, "Le panier compte pareil", 3500, ".ents button::" + said("shop.ui.cart"));
        step(s, "Une autre quantité, un autre prix", 3000, ".chip::64");
        step(s, "Revendre : toujours moins que payé", 4000, ".ents button::" + said("shop.ui.tab_sell"));
        faire(s, "Comptoir refermé", mc -> mc.player.closeContainer(), 800);
        return s;
    }
}
