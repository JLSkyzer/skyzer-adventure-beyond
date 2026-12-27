package fr.eriniumgroup.skyzer.web;

import fr.eriniumgroup.skyzer.economy.borne.BorneMenu;
import fr.eriniumgroup.skyzer.essentials.inspect.InvseeMenu;
import fr.eriniumgroup.skyzer.essentials.util.TrashMenu;
import fr.eriniumgroup.skyzer.messenger.terminal.TerminalMenu;
import fr.eriniumgroup.skyzer.shop.web.ShopEditorMenu;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Chaque écran hybride tient entièrement dans la fenêtre, à toutes les échelles d'interface. */
class HybridPlacementTest {

    private static final int[][] FENETRES = {{854, 480}, {1280, 656}, {1280, 720}, {1920, 1080}};

    /** {largeur du cadre, hauteur du cadre, largeur du panneau latéral}. */
    private static final int[][] ECRANS = {
            {TerminalMenu.PANEL_WIDTH, TerminalMenu.PANEL_HEIGHT, TerminalMenu.SIDE_WIDTH},
            {fr.eriniumgroup.skyzer.messenger.auto.AutoTerminalMenu.PANEL_WIDTH,
                    fr.eriniumgroup.skyzer.messenger.auto.AutoTerminalMenu.PANEL_HEIGHT,
                    fr.eriniumgroup.skyzer.messenger.auto.AutoTerminalMenu.SIDE_WIDTH},
            {BorneMenu.PANEL_WIDTH, BorneMenu.PANEL_HEIGHT, BorneMenu.SIDE_WIDTH},
            {fr.eriniumgroup.skyzer.warehouse.hub.HubMenu.PANEL_WIDTH, fr.eriniumgroup.skyzer.warehouse.hub.HubMenu.PANEL_HEIGHT,
                    fr.eriniumgroup.skyzer.warehouse.hub.HubMenu.SIDE_WIDTH},
            {ShopEditorMenu.PANEL_WIDTH, ShopEditorMenu.PANEL_HEIGHT, 0},
            {TrashMenu.PANEL_WIDTH, TrashMenu.PANEL_HEIGHT, 0},
            {InvseeMenu.PANEL_WIDTH, InvseeMenu.PANEL_HEIGHT, 0},
            {fr.eriniumgroup.skyzer.exchange.trade.TradeMenu.PANEL_WIDTH,
                    fr.eriniumgroup.skyzer.exchange.trade.TradeMenu.PANEL_HEIGHT,
                    fr.eriniumgroup.skyzer.exchange.trade.TradeMenu.SIDE_WIDTH},
            {fr.eriniumgroup.skyzer.mail.relay.MailMenu.PANEL_WIDTH,
                    fr.eriniumgroup.skyzer.mail.relay.MailMenu.PANEL_HEIGHT,
                    fr.eriniumgroup.skyzer.mail.relay.MailMenu.SIDE_WIDTH},
            {fr.eriniumgroup.skyzer.space.equipment.SpaceEquipmentMenu.PANEL_WIDTH,
                    fr.eriniumgroup.skyzer.space.equipment.SpaceEquipmentMenu.PANEL_HEIGHT,
                    fr.eriniumgroup.skyzer.space.equipment.SpaceEquipmentMenu.SIDE_WIDTH},
            {fr.eriniumgroup.skyzer.fusion.FusionMenu.PANEL_WIDTH, fr.eriniumgroup.skyzer.fusion.FusionMenu.PANEL_HEIGHT,
                    fr.eriniumgroup.skyzer.fusion.FusionMenu.SIDE_WIDTH},
    };

    /** Échelle d'interface de Minecraft : la valeur demandée (0 = auto), bornée pour garder 320 x 240. */
    private static int echelle(int w, int h, int demandee) {
        int s = 1;
        while (s != demandee && s < w && s < h && w / (s + 1) >= 320 && h / (s + 1) >= 240) {
            s++;
        }
        return s;
    }

    @Test
    void toutTientDansLaFenetre() {
        for (int[] f : FENETRES) {
            for (int demandee = 0; demandee <= 4; demandee++) {
                int s = echelle(f[0], f[1], demandee);
                int gw = (f[0] + s - 1) / s, gh = (f[1] + s - 1) / s;
                for (int[] e : ECRANS) {
                    HybridPlacement p = HybridPlacement.of(gw, gh, e[0], e[1], e[2]);
                    String ou = f[0] + "x" + f[1] + " échelle " + demandee + ", cadre " + e[0] + "x" + e[1];
                    assertTrue(p.frameX() >= 0 && p.frameX() + e[0] <= gw, ou + " : cadre en largeur");
                    assertTrue(p.frameY() >= 0 && p.frameY() + e[1] <= gh, ou + " : cadre en hauteur");
                    if (e[2] > 0) {
                        HybridPlacement.Side c = p.side();
                        assertTrue(c.x() >= 0 && c.x() + c.w() <= p.frameX(), ou + " : panneau à gauche du cadre");
                        assertTrue(c.y() >= 0 && c.y() + c.h() <= gh, ou + " : panneau en hauteur");
                        assertTrue(c.zoom() >= 0.6, ou + " : panneau illisible, zoom " + c.zoom());
                        assertTrue(c.h() / c.zoom() >= 205, ou + " : panneau trop bas");
                    }
                }
            }
        }
    }

    /** Hub d'échange : les deux cadres commencent à la même hauteur, et le panneau peut descendre aussi bas que le cadre. */
    @Test
    void unPanneauAligneSuitLeCadre() {
        for (int h = 240; h <= 540; h += 7) {
            HybridPlacement p = HybridPlacement.of(640, h, 176, 238, 250, true);
            assertTrue(Math.abs(p.side().y() - p.frameY()) <= 1 && p.side().y() + p.side().h() <= h && p.side().h() >= 237, "hauteur " + h);
        }
    }

    @Test
    void lesDouzeLignesDeLEditeurTiennentDansLaColonne() throws IOException {
        Path dir = Path.of("src/main/resources/assets/skyzer_beyond/html/shop_editor");
        Matcher ligne = Pattern.compile("\\.row \\{[^}]*height: (\\d+)px").matcher(Files.readString(dir.resolve("shop_editor.css")));
        Matcher col = Pattern.compile("id=\"listcol\" data-at=\"\\d+,\\d+,\\d+,(\\d+)\"").matcher(Files.readString(dir.resolve("index.html")));
        assertTrue(ligne.find() && col.find());
        // recherche 11, catégorie 12, pagination 11, trois écarts de 3, puis douze lignes séparées d'une unité
        int voulu = 11 + 12 + 11 + 3 * 3 + 12 * Integer.parseInt(ligne.group(1)) + 11;
        assertTrue(voulu <= Integer.parseInt(col.group(1)), "colonne trop basse : " + voulu);
    }

    @Test
    void lesElementsDeLEditeurRestentDansSonCadre() throws IOException {
        String html = Files.readString(Path.of("src/main/resources/assets/skyzer_beyond/html/shop_editor/index.html"),
                StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("data-at=\"(\\d+),(\\d+),(\\d+),(\\d+)\"").matcher(html);
        int n = 0;
        while (m.find()) {
            n++;
            assertTrue(Integer.parseInt(m.group(1)) + Integer.parseInt(m.group(3)) <= ShopEditorMenu.PANEL_WIDTH, m.group());
            assertTrue(Integer.parseInt(m.group(2)) + Integer.parseInt(m.group(4)) <= ShopEditorMenu.PANEL_HEIGHT, m.group());
        }
        assertTrue(n >= 5);
        for (WebSlotZone z : ShopEditorMenu.ZONES) {
            assertTrue(z.x() + z.width() <= ShopEditorMenu.PANEL_WIDTH && z.y() + z.height() <= ShopEditorMenu.PANEL_HEIGHT, z.id());
        }
    }
}
