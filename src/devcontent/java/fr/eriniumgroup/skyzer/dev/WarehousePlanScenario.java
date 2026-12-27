package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import net.minecraft.client.Minecraft;
import org.apache.logging.log4j.LogManager;

import java.util.List;

import static fr.eriniumgroup.skyzer.dev.FilmActions.page;
import static fr.eriniumgroup.skyzer.dev.FilmActions.useBlock;
import static fr.eriniumgroup.skyzer.dev.FilmKit.faire;
import static fr.eriniumgroup.skyzer.dev.FilmKit.souple;

/**
 * L'Entrepôt, étape 5 (M26) : une grande roue dentée demandée d'un clic, sans aucune carte ; un stock minimum qui se refait
 * seul ; un objet interdit.
 */
final class WarehousePlanScenario extends WarehouseCraftScenario {

    private static final String WHEEL = "create:large_cogwheel", STICK = "minecraft:stick";
    /** Rien que du brut : tout le reste se fabrique. */
    private static final String[] RAW = {"minecraft:oak_log", "minecraft:raw_iron", "minecraft:coal", "minecraft:andesite", "minecraft:cobblestone", "minecraft:redstone", "minecraft:raw_copper", "minecraft:sand",
            "minecraft:diamond", "minecraft:string", "minecraft:leather", "minecraft:lapis_lazuli", "minecraft:clay_ball", "minecraft:bone", "minecraft:birch_log", "minecraft:wheat"};

    WarehousePlanScenario() {
        super("entrepot-5");
    }

    @Override
    String[] goods() {
        return RAW;
    }

    private void find(List<FilmStep> s, String id) {
        faire(s, "Chercher " + id, mc -> page(mc, "var i=document.getElementById('search');i.value='" + name(id) + "';i.dispatchEvent(new Event('input'));"), 1500);
        pick(s, id, 1500);
    }

    private static void amount(Minecraft mc, int n) {
        page(mc, "var i=document.querySelector('#wish input');i.value='" + n + "';i.dispatchEvent(new Event('input'));");
    }

    private static void make(Minecraft mc) {
        page(mc, "document.querySelector('#wish .seve').click();");
    }

    private void write(List<FilmStep> s, String what, String field, String text) {
        faire(s, what, mc -> page(mc, "var i=document.getElementById('" + field + "');i.focus();i.value='" + text + "';i.blur();"), 1500);
    }

    private long followed;

    /** Au journal, toutes les 5 s : où en est chaque étape, et combien de Porteurs travaillent. */
    private boolean follow(Minecraft mc) {
        if (System.nanoTime() - followed > 5e9) {
            followed = System.nanoTime();
            server(mc, (l, p) -> {
                WarehouseService w = WarehouseService.get(p.server);
                LogManager.getLogger("skyzer-film").info("[film] étapes : {} ; voyages : {}", w.orders(w.net(tile(l, PANEL))).stream().map(o -> o.card.result().key().token() + " " + o.made + "/" + o.wanted() + " " + o.cause).toList(),
                        w.trips().stream().map(t -> t.kind + " " + t.stops.size()).toList());
            });
        }
        return true;
    }

    @Override
    protected void story(List<FilmStep> s) {
        faire(s, "Le hall", mc -> server(mc, (l, p) -> hall(l)), 4000);
        faire(s, "L'entrepôt", mc -> server(mc, this::warehouse), 6000);
        faire(s, "Contrôle", mc -> server(mc, (l, p) -> check(l)), 500);
        view(s, "Caméra libre", true, 200);
        move(s, "Que du brut", 6000, k -> abs(4 + 12 * k, 2.6, 5.2), k -> abs(6 + 12 * k, 1.8, 1));
        photo(s, "brut");

        // un objet que l'Entrepôt n'a jamais eu
        open(s, "Le Panneau", PANEL, 2.9);
        find(s, WHEEL);
        photo(s, "chemin");
        faire(s, "Le chemin", mc -> {}, 2500);
        faire(s, "Combien", mc -> amount(mc, 16), 2500);
        photo(s, "chemin-16");
        faire(s, "Fabriquer", WarehousePlanScenario::make, 1500);
        faire(s, "En cours", mc -> tab(mc, "orders"), 3000);
        photo(s, "etapes");
        close(s);
        move(s, "Tout l'atelier s'y met", 14_000, k -> abs(20 - 13 * k, 3.4, 13), k -> abs(16 - 9 * k, .8, 7.4));
        photo(s, "atelier");
        until(s, "Les étapes", 85, false, mc -> follow(mc) && made(mc, WHEEL, 1));
        until(s, "Les étapes, suite", 60, false, mc -> follow(mc) && made(mc, WHEEL, 1));
        move(s, "La Station finit", 9000, k -> abs(9 - k, 2.4, 10.4), k -> abs(6.3, .9, 7.4));
        until(s, "Les étapes, puis", 85, false, mc -> follow(mc) && made(mc, WHEEL, 1));
        until(s, "Les étapes, encore", 85, true, mc -> follow(mc) && made(mc, WHEEL, 1));
        until(s, "Les seize", 90, true, mc -> made(mc, WHEEL, 16));
        stand(s, "Le Terminal", 20.2, 10.6, 18.5, .6, 7.5, 2500);
        photo(s, "terminal");

        // garder un minimum, ne jamais utiliser
        open(s, "Le Panneau, réglages", PANEL, 2.9);
        find(s, "minecraft:birch_log");
        faire(s, "Ne pas utiliser", mc -> page(mc, "document.getElementById('ban').click();"), 2000);
        photo(s, "interdit");
        find(s, STICK);
        write(s, "Garder 64 bâtons", "min", "64");
        photo(s, "minimum");
        faire(s, "Tout le stock", mc -> page(mc, "var i=document.getElementById('search');i.value='';i.dispatchEvent(new Event('input'));"), 1000);
        faire(s, "Il s'y met seul", mc -> tab(mc, "orders"), 9000);
        photo(s, "seul");
        close(s);
        move(s, "Les bâtons", 9000, k -> abs(9 + 6 * k, 4.4, 13.6), k -> abs(8 + 4 * k, .9, 5));
        until(s, "Fini", 85, true, this::calm);
        open(s, "Le compte y est", PANEL, 2.9);
        pick(s, STICK, 2500);
        photo(s, "fin");
        close(s);
        faire(s, "Compte", mc -> server(mc, (l, p) -> {
            WarehouseNet net = WarehouseService.get(p.server).net(tile(l, PANEL));
            LogManager.getLogger("skyzer-film").info("[film] stock : {} bâtons, {} bouleaux ; {} passage(s) en force", net.stock().getOrDefault(key(STICK), 0L), net.stock().getOrDefault(key("minecraft:birch_log"), 0L), net.traffic.forced());
        }), 500);
    }
}
