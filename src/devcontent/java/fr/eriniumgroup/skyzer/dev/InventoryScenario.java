package fr.eriniumgroup.skyzer.dev;

import com.mojang.authlib.GameProfile;
import fr.eriniumgroup.skyzer.client.screens.inventory.InventoryRail;
import fr.eriniumgroup.skyzer.client.screens.tab.PlayerListHud;
import fr.eriniumgroup.skyzer.crew.Crest;
import fr.eriniumgroup.skyzer.screens.tab.TabStatus;
import fr.eriniumgroup.skyzer.screens.tab.TabStatusNet;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static fr.eriniumgroup.skyzer.dev.FilmActions.clickAt;
import static fr.eriniumgroup.skyzer.dev.FilmActions.cmd;
import static fr.eriniumgroup.skyzer.dev.FilmActions.keyOnScreen;
import static fr.eriniumgroup.skyzer.dev.FilmActions.page;
import static fr.eriniumgroup.skyzer.dev.FilmKit.faire;
import static fr.eriniumgroup.skyzer.dev.FilmKit.souple;

/** L'inventaire habillé et son tiroir, l'équipement spatial, la liste des joueurs et le blason d'Équipage, dans un monde solo. */
final class InventoryScenario implements FilmScenario {

    private static final String[] NAMES = {"Alya", "Boreal", "Cendre", "Doriane", "Elwin", "Fauve", "Galene", "Hesper", "Iris", "Juno",
            "Kestrel", "Lune", "Marlow", "Nerys", "Orion", "Perle", "Quill", "Rowan", "Saule", "Tamsin", "Umbre", "Vesper", "Wren", "Yael"};
    private static final String[] WORLDS = {"minecraft:overworld", "minecraft:the_nether", "ad_astra:mars", "skyzer_beyond:frozen_city",
            "minecraft:overworld", "ad_astra:moon", "skyzer_beyond:skyzer_moon", "minecraft:the_end"};
    private static final Crest[] CRESTS = {new Crest("shield", "moon", 0x2F6FDE, 0xE8EEFC), new Crest("hexagon", "chevron", 0x9B2C5E, 0xFBBF24),
            new Crest("circle", "star", 0x1F7A5C, 0xFFC9A8)};
    private static final String[] TAGS = {"NORD", "BRAISE", "SEVE"};

    private int number;

    @Override
    public String id() {
        return "inventaire";
    }

    @Override
    public boolean titre() {
        return true;
    }

    @Override
    public boolean login() {
        return true;
    }

    private void photo(List<FilmStep> s, String name) {
        MenusScenario.photo(s, "film-inventaire", ++number, name);
    }

    @Override
    public List<FilmStep> steps() {
        List<FilmStep> s = new ArrayList<>();
        faire(s, "Écran titre", MenusScenario::lockWindow, 3000);
        faire(s, "Un monde solo neuf", MenusScenario::create, 2000);
        for (int i = 0; i < 6; i++) {
            souple(s, "Création du monde", mc -> {}, mc -> mc.level != null && mc.player != null && MenusScenario.anchor(mc) != null,
                    80_000, 500, FilmActions::screenName);
        }
        faire(s, "Entrée dans le monde", mc -> {}, 15_000);
        souple(s, "Page d'accueil refermée", mc -> {
            if (mc.screen != null) {
                keyOnScreen(mc, 256);
            }
        }, mc -> mc.screen == null, 10_000, 1000);
        faire(s, "Mise en place", mc -> {
            cmd(mc, "gamemode survival");
            cmd(mc, "time set 2500");
            cmd(mc, "weather clear 1000000");
            cmd(mc, "eco give " + mc.player.getGameProfile().getName() + " 12500");
            cmd(mc, "xp set @s 27 levels");
            for (String i : new String[] {"iron_chestplate", "bread 32", "torch 64", "oak_log 48", "diamond 7", "iron_pickaxe", "map"}) {
                cmd(mc, "give @s minecraft:" + i);
            }
        }, 3000);

        faire(s, "Inventaire", mc -> open(mc, .5, .95), 3500);
        photo(s, "inventaire");
        for (int i = 0; i < 9; i++) {
            int n = i;
            faire(s, "Bouton " + (i + 1), mc -> overButton(mc, n), 900);
            if (i == 0 || i == 3 || i == 8) {
                photo(s, "bouton-" + (i + 1));
            }
        }
        faire(s, "Case survolée", mc -> {
            AbstractContainerScreen<?> c = (AbstractContainerScreen<?>) mc.screen;
            mouse(mc, c.getGuiLeft() + 34, c.getGuiTop() + 92);
        }, 1200);
        photo(s, "case");
        faire(s, "Effets actifs", mc -> {
            mouse(mc, 320, 340);
            cmd(mc, "effect give @s minecraft:speed 60 1 true");
            cmd(mc, "effect give @s minecraft:night_vision 60 0 true");
        }, 2000);
        photo(s, "effets");
        faire(s, "Clic sur Chroniques", mc -> clickButton(mc, 0), 3500);
        photo(s, "clic-chroniques");
        faire(s, "Échap", mc -> keyOnScreen(mc, 256), 1200);

        faire(s, "Inventaire", mc -> open(mc, .5, .95), 1500);
        faire(s, "Clic sur Équipage", mc -> clickButton(mc, 1), 4000);
        photo(s, "equipage");
        faire(s, "Nom et étiquette", mc -> page(mc, "[['name','Les Veilleurs'],['tag','VEIL']].forEach(function(f){"
                + "var e=document.querySelector('[data-f='+f[0]+']');e.value=f[1];e.dispatchEvent(new Event('input'));});"), 1200);
        faire(s, "Une forme", mc -> page(mc, "document.querySelectorAll('.pickers')[0].children[3].click()"), 1000);
        faire(s, "Un motif", mc -> page(mc, "document.querySelectorAll('.pickers')[1].children[8].click()"), 1000);
        faire(s, "La forme ajoutée au dossier", mc -> page(mc, "var g=document.querySelectorAll('.pickers')[0];g.lastChild.click();"), 1500);
        photo(s, "forme-ajoutee");
        for (int i = 0; i <= 10; i++) {
            double t = i / 10.0;
            faire(s, "La teinte, au curseur", mc -> page(mc, drag("cp-hue", .05 + .6 * t, .5)), 260);
        }
        for (int i = 0; i <= 10; i++) {
            double t = i / 10.0;
            faire(s, "La nuance, au curseur", mc -> page(mc, drag("cp-sq", .95 - .35 * t, .1 + .25 * t)), 260);
        }
        faire(s, "La couleur choisie", mc -> {}, 1200);
        photo(s, "couleur");
        faire(s, "Fonder l'Équipage", mc -> page(mc, "document.querySelector('.form .kit-btn.seve').click()"), 3500);
        photo(s, "equipage-fonde");
        faire(s, "Échap", mc -> keyOnScreen(mc, 256), 1200);
        faire(s, "Inventaire", mc -> open(mc, .5, .95), 2500);
        photo(s, "inventaire-blason");

        faire(s, "Équipement spatial", mc -> clickButton(mc, 9), 4000);
        photo(s, "spatial");
        faire(s, "Case vide survolée", mc -> {
            AbstractContainerScreen<?> c = (AbstractContainerScreen<?>) mc.screen;
            var slot = c.getMenu().slots.get(4);
            mouse(mc, c.getGuiLeft() + slot.x + 8, c.getGuiTop() + slot.y + 8);
        }, 1800);
        photo(s, "spatial-survol");
        faire(s, "Échap", mc -> keyOnScreen(mc, 256), 1200);

        faire(s, "Mode créatif", mc -> cmd(mc, "gamemode creative"), 1500);
        faire(s, "Inventaire créatif", mc -> open(mc, .5, .95), 3500);
        photo(s, "creatif");
        faire(s, "Recherche", mc -> tab(mc, CreativeModeTabs.SEARCH), 2500);
        photo(s, "creatif-recherche");
        faire(s, "Sac du créatif", mc -> tab(mc, CreativeModeTabs.INVENTORY), 2500);
        photo(s, "creatif-sac");
        faire(s, "Bouton survolé", mc -> overButton(mc, 4), 1500);
        photo(s, "creatif-bouton");
        faire(s, "Menus refermés", mc -> mc.setScreen(null), 800);

        faire(s, "Liste des joueurs", mc -> mc.options.keyPlayerList.setDown(true), 3500);
        photo(s, "tab-seul");
        faire(s, "Avec Ctrl", mc -> {
            PlayerListHud.forceWorlds(true);
            serverTabInfo().setDown(true); // sa touche tenue : sa liste ne doit pas s'afficher
        }, 3000);
        photo(s, "tab-mondes");
        faire(s, "Cinq joueurs", mc -> {
            serverTabInfo().setDown(false);
            PlayerListHud.forceWorlds(false);
            company(mc, 4);
        }, 3000);
        photo(s, "tab-cinq");
        faire(s, "Avec Ctrl", mc -> PlayerListHud.forceWorlds(true), 2500);
        photo(s, "tab-cinq-mondes");
        faire(s, "Vingt-cinq joueurs", mc -> {
            PlayerListHud.forceWorlds(false);
            company(mc, NAMES.length);
        }, 3000);
        photo(s, "tab-vingt-cinq");
        faire(s, "Liste refermée", mc -> mc.options.keyPlayerList.setDown(false), 500);
        faire(s, "Fin", mc -> {}, 1000);
        return s;
    }

    // ---------------------------------------------------------------- souris

    /** Place la souris du jeu, en pixels d'interface, sans toucher à celle de Windows. */
    private static void mouse(Minecraft mc, double x, double y) {
        double g = mc.getWindow().getGuiScale();
        ObfuscationReflectionHelper.setPrivateValue(MouseHandler.class, mc.mouseHandler, x * g, "f_91507_");
        ObfuscationReflectionHelper.setPrivateValue(MouseHandler.class, mc.mouseHandler, y * g, "f_91508_");
    }

    private static void open(Minecraft mc, double x, double y) {
        mc.setScreen(new InventoryScreen(mc.player));
        mouse(mc, mc.getWindow().getGuiScaledWidth() * x, mc.getWindow().getGuiScaledHeight() * y);
    }

    private static double[] button(Minecraft mc, int i) {
        Rect2i r = InventoryRail.area(mc.screen);
        if (r == null) {
            throw new IllegalStateException("tiroir absent sur " + FilmActions.screenName(mc));
        }
        return new double[] {r.getX() + 5 + i % 2 * 24 + 11, r.getY() + 5 + i / 2 * 24 + 11};
    }

    private static void overButton(Minecraft mc, int i) {
        double[] p = button(mc, i);
        mouse(mc, p[0], p[1]);
    }

    private static void clickButton(Minecraft mc, int i) {
        double[] p = button(mc, i);
        double g = mc.getWindow().getGuiScale();
        clickAt(mc, p[0] * g, p[1] * g);
    }

    private static void tab(Minecraft mc, net.minecraft.resources.ResourceKey<CreativeModeTab> tab) {
        try {
            ObfuscationReflectionHelper.findMethod(CreativeModeInventoryScreen.class, "m_98560_", CreativeModeTab.class)
                    .invoke(mc.screen, BuiltInRegistries.CREATIVE_MODE_TAB.get(tab));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Un vrai geste de souris dans la page : appui, déplacement, relâche, à une position donnée en parts de l'élément. */
    private static String drag(String css, double x, double y) {
        return "(function(){var e=document.querySelector('." + css + "'),r=e.getBoundingClientRect(),o={bubbles:true,clientX:r.left+r.width*" + x
                + ",clientY:r.top+r.height*" + y + "};e.dispatchEvent(new MouseEvent('mousedown',o));document.dispatchEvent(new MouseEvent('mouseup',o));})()";
    }

    private static KeyMapping serverTabInfo() {
        try {
            return (KeyMapping) Class.forName("com.black_dog20.servertabinfo.client.keybinds.Keybinds").getField("SHOW").get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---------------------------------------------------------------- figurants

    /** Des joueurs factices dans la liste : le vrai paquet du jeu pour les noms, la vraie réponse du serveur complétée pour le reste. */
    private static void company(Minecraft mc, int count) {
        var server = mc.getSingleplayerServer();
        UUID me = mc.player.getUUID();
        List<TabStatus.Player> extras = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int crew = i % 5;
            extras.add(new TabStatus.Player(UUIDUtil.createOfflinePlayerUUID(NAMES[i]), new ResourceLocation(WORLDS[i % WORLDS.length]), 3 + i * 7 % 60,
                    i * 13 % 140, crew < 3 ? TAGS[crew] : "", crew < 3 ? CRESTS[crew].textColor() : 0, crew < 3 ? CRESTS[crew] : null));
        }
        TabStatusNet.setClientSink(s -> {
            List<TabStatus.Player> all = new ArrayList<>(s.players());
            all.addAll(extras);
            PlayerListHud.receive(new TabStatus(s.maxPlayers(), s.tickMs(), all, s.worlds()));
        });
        server.execute(() -> {
            ServerPlayer real = server.getPlayerList().getPlayer(me);
            List<ServerPlayer> fakes = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                ServerPlayer p = FakePlayerFactory.get(server.overworld(), new GameProfile(UUIDUtil.createOfflinePlayerUUID(NAMES[i]), NAMES[i]));
                p.latency = 18 + i * 97 % 460;
                fakes.add(p);
            }
            real.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(fakes));
        });
    }
}
