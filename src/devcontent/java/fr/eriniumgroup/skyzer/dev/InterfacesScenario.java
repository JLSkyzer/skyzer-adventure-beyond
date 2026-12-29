package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.client.screens.pause.SkyzerPauseScreen;
import fr.eriniumgroup.skyzer.client.web.HybridWebScreen;
import fr.eriniumgroup.skyzer.crew.Crest;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.chronicles.book.BookActions;
import fr.eriniumgroup.skyzer.chronicles.editor.EditorActions;
import fr.eriniumgroup.skyzer.client.web.settings.SettingsScreen;
import fr.eriniumgroup.skyzer.codex.CodexItems;
import fr.eriniumgroup.skyzer.codex.CodexService;
import fr.eriniumgroup.skyzer.codex.daily.DailyScreen;
import fr.eriniumgroup.skyzer.codex.web.CodexScreen;
import fr.eriniumgroup.skyzer.contracts.web.ContractsScreen;
import fr.eriniumgroup.skyzer.contracts.block.ContractsContent;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.domain.DomainPlots;
import fr.eriniumgroup.skyzer.domain.DomainService;
import fr.eriniumgroup.skyzer.domain.Plot;
import fr.eriniumgroup.skyzer.domain.web.DomainScreen;
import fr.eriniumgroup.skyzer.domain.web.PlotScreen;
import fr.eriniumgroup.skyzer.essentials.kit.KitScreens;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportTarget;
import fr.eriniumgroup.skyzer.essentials.warp.Warp;
import fr.eriniumgroup.skyzer.essentials.warp.WarpScreen;
import fr.eriniumgroup.skyzer.essentials.warp.WarpService;
import fr.eriniumgroup.skyzer.exchange.directory.DirectoryWebActions;
import fr.eriniumgroup.skyzer.exchange.order.OrderService;
import fr.eriniumgroup.skyzer.exchange.order.OrderWebActions;
import fr.eriniumgroup.skyzer.exchange.stall.OfferMode;
import fr.eriniumgroup.skyzer.exchange.stall.StallBlockEntity;
import fr.eriniumgroup.skyzer.exchange.stall.StallOffer;
import fr.eriniumgroup.skyzer.exchange.trade.TradeService;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import fr.eriniumgroup.skyzer.mail.relay.MailScreens;
import fr.eriniumgroup.skyzer.shop.web.ShopEditorHandlers;
import fr.eriniumgroup.skyzer.space.city.quarter.Challenges;
import fr.eriniumgroup.skyzer.space.city.quarter.Quarter;
import fr.eriniumgroup.skyzer.space.equipment.SpaceEquipmentMenu;
import fr.eriniumgroup.skyzer.spawn.board.PantheonScreen;
import fr.eriniumgroup.skyzer.spawn.tavern.RumorScreen;
import fr.eriniumgroup.skyzer.spawn.tavern.TavernScreen;
import fr.eriniumgroup.skyzer.spawn.welcome.WelcomeScreen;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlock;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.remote.RemoteBlockEntity;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.apache.logging.log4j.LogManager;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;
import static fr.eriniumgroup.skyzer.dev.FilmKit.*;

/** Toutes les interfaces en jeu, ouvertes comme un joueur, dans un Entrepôt vivant ; une image par écran et par sous-page. */
final class InterfacesScenario extends WarehouseCreateScenario {

    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    private static final BlockPos BORNE = new BlockPos(6, 0, 14);

    /** Seulement les trois premiers écrans portés. */
    private final boolean pilots;

    InterfacesScenario(String id) {
        super(id);
        pilots = id.endsWith("-pilotes");
    }

    private void block(ServerLevel l, BlockPos p, String id) {
        Block b = FilmActions.block(id);
        BlockState st = b.defaultBlockState();
        if (st.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            st = st.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        }
        put(l, p, st);
    }

    private void people(ServerLevel l, ServerPlayer p) {
        CrewService crews = CrewService.get(p.server);
        EconomyService.get(p.server).credit(p.getUUID(), 1_248_000, TxType.ADMIN, "film");
        crews.found(p, "Les Veilleurs", "VEIL", new Crest("shield", "chevron", 0x1F8F7D, 0xFF7A45));
        var crew = crews.of(p.getUUID()).orElseThrow();
        for (String n : List.of("Lyra", "Orin", "Nox")) {
            ServerPlayer b = FilmServer.bot(l, n);
            crews.invite(p, b.getUUID(), n);
            crews.join(b, crew.id());
        }
        crews.deposit(p, 500_000, "");
        crews.withdraw(p, 24_000, "Rails du deuxième étage");
        crews.deposit(p, 86_500, "Vente de lingots");
    }

    private static void pockets(ServerPlayer p) {
        p.getInventory().clearContent();
        String[] items = {"skyzer_beyond:bill_100", "skyzer_beyond:coin_10", "minecraft:oak_planks", "minecraft:iron_ingot", "minecraft:redstone", "minecraft:diamond", "skyzer_beyond:sap_crystal", "minecraft:cooked_beef", "minecraft:cobblestone"};
        int[] n = {3, 14, 48, 64, 37, 7, 9, 16, 64}, at = {9, 10, 11, 12, 20, 21, 4, 0, 30};
        for (int i = 0; i < items.length; i++) {
            p.getInventory().setItem(at[i], new ItemStack(FilmActions.item(items[i]), n[i]));
        }
        p.inventoryMenu.broadcastChanges();
    }

    /** Clique la n-ième entrée de gauche, puis prend l'image. */
    private void nav(List<FilmStep> s, String name, int n) {
        faire(s, name, mc -> page(mc, "document.querySelectorAll('.ents button')[" + n + "].click()"), 1100);
        photo(s, name);
    }

    private void click(List<FilmStep> s, String name, String selector, int ms) {
        faire(s, name, mc -> page(mc, "var e=document.querySelector('" + selector + "');if(e){e.click()}"), ms);
    }

    private static void cells(Minecraft mc) {
        if (mc.screen instanceof HybridWebScreen<?> h) {
            LogManager.getLogger("skyzer-film").info("[film] cases {} : {}", h.screenId(), h.shownZones().entrySet().stream()
                    .map(e -> e.getKey() + java.util.Arrays.toString(e.getValue())).toList());
        }
    }

    private void menuCrew(List<FilmStep> s) {
        faire(s, "Menu Échap", mc -> mc.pauseGame(false), 3500);
        photo(s, "echap");
        faire(s, "Clic sur Équipage", mc -> clickAt(mc, 910, 125), 90);
        photo(s, "equipage-envol-1");
        faire(s, "Envol", mc -> {}, 120);
        photo(s, "equipage-envol-2");
        faire(s, "Équipage posé", mc -> {}, 2500);
        photo(s, "equipage-membres");
        for (int i = 1; i < 8; i++) {
            nav(s, "equipage-" + i, i);
        }
        faire(s, "Échap ramène au menu", mc -> keyOnScreen(mc, 256), 120);
        photo(s, "retour-menu-1");
        faire(s, "Menu revenu", mc -> {}, 2000);
        photo(s, "retour-menu-2");
        souple(s, "Le menu Échap est là", mc -> {}, mc -> mc.screen instanceof SkyzerPauseScreen, 2000, 0);
        faire(s, "Retour au jeu", mc -> mc.setScreen(null), 800);
    }

    private void borne(List<FilmStep> s) {
        faire(s, "Dans le sac", mc -> server(mc, (l, p) -> pockets(p)), 600);
        open(s, "La Borne", BORNE, 2.2);
        faire(s, "Les cases", InterfacesScenario::cells, 100);
        faire(s, "Sans bulles", InterfacesScenario::quiet, 300);
        photo(s, "borne-retirer");
        faire(s, "Le montant", mc -> page(mc, "document.querySelector('[data-f=amount]').focus()"), 400);
        faire(s, "155,60", mc -> typeOnScreen(mc, "155,60"), 900);
        faire(s, "Sans bulles", InterfacesScenario::quiet, 300);
        photo(s, "borne-montant");
        faire(s, "Entrée", mc -> keyOnScreen(mc, 257), 1600);
        photo(s, "borne-retire");
        nav(s, "borne-deposer", 1);
        faire(s, "Les billets", mc -> quickMove(mc, "skyzer_beyond:bill_100"), 1200);
        photo(s, "borne-depot");
        nav(s, "borne-virer", 2);
        nav(s, "borne-historique", 3);
        faire(s, "Une pile en main", mc -> {
            int[] at = ((HybridWebScreen<?>) mc.screen).slotCenter(2);
            clickAt(mc, at[0], at[1]);
        }, 500);
        photo(s, "borne-objet-porte");
        faire(s, "Survol d'une case", mc -> {
            int[] at = ((HybridWebScreen<?>) mc.screen).slotCenter(2);
            clickAt(mc, at[0], at[1]);
        }, 900);
        photo(s, "borne-survol");
        close(s);
    }

    // ---------------------------------------------------------------- WebDisplays, par le pont « mcef »

    private static final BlockPos WALL = new BlockPos(0, 0, 12);

    /** Un écran WebDisplays posé et réglé comme un joueur, une page d'Internet dedans, un de nos écrans par-dessus, puis cassé. */
    private void webDisplays(List<FilmStep> s) {
        faire(s, "Le mur d'écrans", mc -> server(mc, (l, p) -> {
            p.getInventory().clearContent();
            for (int x = 0; x < 4; x++) {
                for (int y = 0; y < 3; y++) {
                    put(l, WALL.offset(x, y, 0), FilmActions.block("webdisplays:screen").defaultBlockState());
                }
            }
        }), 1500);
        stand(s, "Devant le mur", 2, 16.4, 2, 1.5, 13, 1000);
        faire(s, "Avant", mc -> LOG.info("[film] navigateurs vivants avant : {}", browsers()), 0);
        faire(s, "Clic : l'écran s'allume", mc -> useFront(mc, at(WALL.getX() + 1, 1, WALL.getZ()), Direction.SOUTH), 6000);
        photo(s, "page-d-accueil");
        faire(s, "Ce que le mur sait de lui", mc -> {
            LOG.info("[film] écran côté client : {}", screen(mc.level));
            server(mc, (l, p) -> LOG.info("[film] écran côté serveur : {}", screen(l)));
        }, 500);
        faire(s, "Accroupi", mc -> server(mc, (l, p) -> p.setShiftKeyDown(true)), 300);
        faire(s, "Clic accroupi : l'adresse", mc -> useFront(mc, at(WALL.getX() + 1, 1, WALL.getZ()), Direction.SOUTH), 1500);
        faire(s, "Debout", mc -> server(mc, (l, p) -> p.setShiftKeyDown(false)), 300);
        faire(s, "L'adresse", mc -> address(mc, false), 500);
        photo(s, "adresse");
        faire(s, "Validée", mc -> address(mc, true), 9000);
        faire(s, "Refermé", mc -> mc.setScreen(null), 500);
        stand(s, "Devant la page", 2, 16.4, 2, 1.5, 13, 1500);
        photo(s, "page-internet");
        faire(s, "La page telle que Chromium l'a peinte", mc -> {
            var e = (fr.eriniumgroup.mcef.client.MCEFBrowser) wall(mc);
            com.mojang.blaze3d.systems.RenderSystem.bindTexture(e.getRenderer().getTextureID());
            int w = org.lwjgl.opengl.GL11.glGetTexLevelParameteri(3553, 0, 4096), h = org.lwjgl.opengl.GL11.glGetTexLevelParameteri(3553, 0, 4097);
            LOG.info("[film] texture de la page : {} x {}", w, h);
            try (var image = new com.mojang.blaze3d.platform.NativeImage(w, h, false)) {
                image.downloadTexture(0, false);
                image.writeToFile(new java.io.File("film-" + id() + "/vues/texture-page.png"));
            } catch (java.io.IOException ex) {
                throw new IllegalStateException(ex);
            }
        }, 100);
        faire(s, "La page tente de parler à nos écrans", mc -> wall(mc).executeJavaScript("var d=document.body;d.style.fontSize='40px';d.textContent='pas de reponse';"
                + "if(window.skyzerQuery){skyzerQuery({request:JSON.stringify({action:'kit:open'}),onSuccess:function(){d.textContent='OUVERT'},onFailure:function(c,m){d.textContent='REFUSE '+c}})}else{d.textContent='REFUSE, rien a appeler'}",
                "https://example.com", 0), 2500);
        faire(s, "Sa réponse", mc -> wall(mc).getText(t -> LOG.info("[film] la page dit : {}", t)), 1000);
        photo(s, "securite");
        faire(s, "Dans le sac", mc -> server(mc, (l, p) -> pockets(p)), 600);
        open(s, "La Borne, WebDisplays allumé", BORNE, 2.2);
        photo(s, "borne");
        close(s);
        faire(s, "Avant de casser", mc -> LOG.info("[film] navigateurs vivants, écran allumé : {}", browsers()), 0);
        stand(s, "Devant la page", 2, 16.4, 2, 1.5, 13, 1000);
        photo(s, "page-encore-la");
        view(s, "En main", false, 1000);
        stand(s, "À portée", 2, 16.4, 2, 1.5, 13, 1000);
        faire(s, "Cassé par le joueur", mc -> mc.gameMode.startDestroyBlock(at(WALL.getX(), WALL.getY(), WALL.getZ()), Direction.SOUTH), 2500);
        faire(s, "Après", mc -> LOG.info("[film] bloc cassé : {} ; navigateurs vivants après : {} ; souris au jeu : {}",
                mc.level.getBlockState(at(WALL.getX(), WALL.getY(), WALL.getZ())).isAir(), browsers(), mc.screen == null), 0);
        photo(s, "casse");
        // un écran resté allumé quand on quitte le jeu : Chromium le ferme depuis un autre fil
        faire(s, "Remis", mc -> server(mc, (l, p) -> put(l, WALL, FilmActions.block("webdisplays:screen").defaultBlockState())), 500);
        faire(s, "Rallumé", mc -> useFront(mc, at(WALL.getX() + 1, 1, WALL.getZ()), Direction.SOUTH), 3000);
        faire(s, "Retiré sans prévenir", mc -> server(mc, (l, p) -> put(l, WALL, Blocks.AIR.defaultBlockState())), 1000);
        faire(s, "Restant à la fermeture", mc -> LOG.info("[film] navigateurs vivants à la fermeture : {}", browsers()), 0);
    }

    /** Écrit l'adresse dans la fenêtre de WebDisplays, ou la valide comme son bouton. */
    private static void address(Minecraft mc, boolean send) {
        if (mc.screen == null || !mc.screen.getClass().getName().equals("net.montoyo.wd.client.gui.GuiSetURL2")) {
            throw new IllegalStateException("WebDisplays n'a pas ouvert son écran d'adresse : " + mc.screen);
        }
        try {
            var c = mc.screen.getClass();
            if (send) {
                var m = c.getDeclaredMethod("validate", String.class);
                m.setAccessible(true);
                m.invoke(mc.screen, "https://example.com");
            } else {
                var f = c.getDeclaredField("tfURL");
                f.setAccessible(true);
                Object field = f.get(mc.screen);
                field.getClass().getMethod("setText", String.class).invoke(field, "https://example.com");
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private String screen(net.minecraft.world.level.Level l) {
        try {
            for (BlockPos p : BlockPos.betweenClosed(at(WALL.getX(), 0, WALL.getZ()), at(WALL.getX() + 3, 2, WALL.getZ()))) {
                var be = l.getBlockEntity(p);
                if (be != null && be.getClass().getName().equals("net.montoyo.wd.entity.ScreenBlockEntity")) {
                    Object d = be.getClass().getMethod("getScreen", int.class).invoke(be, 0);
                    var out = new StringBuilder(p.toShortString());
                    for (String f : List.of("side", "size", "resolution", "rotation")) {
                        out.append(' ').append(f).append('=').append(d.getClass().getField(f).get(d));
                    }
                    return out.toString();
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return "aucun";
    }

    /** Le navigateur du mur, par réflexion : WebDisplays n'est pas une dépendance du projet. */
    private org.cef.browser.CefBrowser wall(Minecraft mc) {
        try {
            for (BlockPos p : BlockPos.betweenClosed(at(WALL.getX(), 0, WALL.getZ()), at(WALL.getX() + 3, 2, WALL.getZ()))) {
                var be = mc.level.getBlockEntity(p);
                if (be != null && be.getClass().getName().equals("net.montoyo.wd.entity.ScreenBlockEntity")) {
                    Object data = be.getClass().getMethod("getScreen", int.class).invoke(be, 0);
                    Object b = data.getClass().getField("browser").get(data);
                    if (b != null) {
                        LOG.info("[film] navigateur du mur : {} ({})", b.getClass().getName(), b.getClass().getSuperclass().getName());
                        return (org.cef.browser.CefBrowser) b;
                    }
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        throw new IllegalStateException("aucun navigateur WebDisplays");
    }

    private static int browsers() {
        try {
            var f = Class.forName("fr.eriniumgroup.mcef.client.MCEF").getDeclaredField("LIVE_BROWSERS");
            f.setAccessible(true);
            return ((java.util.Set<?>) f.get(null)).size();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Les vraies cases doivent rester sur leur dessin quelle que soit la fenêtre, et quelle que soit l'échelle d'interface. */
    private void sizes(List<FilmStep> s) {
        faire(s, "Dans le sac", mc -> server(mc, (l, p) -> pockets(p)), 600);
        int[][] all = {{854, 480}, {1280, 720}, {1920, 1080}, {1720, 720}};
        for (int[] z : all) {
            for (int scale = 1; scale <= (z[1] >= 1080 ? 4 : z[1] >= 720 ? 3 : 2); scale++) {
                int n = scale;
                String tag = z[0] + "x" + z[1] + "-" + scale;
                faire(s, tag, mc -> {
                    org.lwjgl.glfw.GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), z[0], z[1]);
                    mc.options.guiScale().set(n);
                    mc.resizeDisplay();
                }, 900);
                open(s, "Borne " + tag, BORNE, 2.2);
                nav(s, "borne-" + tag, 1);
                close(s);
                souple(s, "poubelle-" + tag, mc -> cmd(mc, "trash"), FilmActions::painted, 12_000, 2200);
                pages(s, "poubelle-" + tag, 1);
                faire(s, "Refermé", mc -> mc.player.closeContainer(), 400);
            }
        }
    }

    private void coupler(List<FilmStep> s) {
        BlockPos in = new BlockPos(5, 0, WORK - 1);
        view(s, "Devant la chaîne", false, 200);
        stand(s, "Devant l'entrée, posé", in.getX() + 1.5, WORK + 1.9, in.getX() + .5, .6, in.getZ() + .9, 900);
        souple(s, "Le Coupleur", mc -> useBlock(mc, at(in.getX(), 0, in.getZ())), FilmActions::painted, 15_000, 2500);
        photo(s, "coupleur-debut");
        nav(s, "coupleur-seul", 0);
        nav(s, "coupleur-debut-2", 1);
        close(s);
    }

    @Override
    protected void story(List<FilmStep> s) {
        decor(s);
        faire(s, "Des gens", mc -> server(mc, this::people), 2500);
        faire(s, "Des blocs", mc -> server(mc, (l, p) -> block(l, BORNE, "skyzer_beyond:borne")), 1500);
        faire(s, "Sans bulles de progrès", mc -> mc.getToasts().clear(), 200);
        view(s, "Dans l'atelier", false, 300);
        stand(s, "Dans l'atelier, posé", 20, 15, 10, 1, 6, 1500);
        if (id().endsWith("-webdisplays")) {
            webDisplays(s);
            return;
        }
        if (id().endsWith("-tailles")) {
            sizes(s);
            return;
        }
        menuCrew(s);
        borne(s);
        coupler(s);
        if (pilots) {
            return;
        }
        faire(s, "Tout le reste", mc -> server(mc, this::everything), 4000);
        extras(s);
        reading(s);
        cards(s);
        lists(s);
        trade(s);
        machines(s);
        store(s);
    }

    // ---------------------------------------------------------------- les autres écrans

    private static final BlockPos COUNTER = new BlockPos(0, 0, 14), STALL = new BlockPos(2, 0, 14), ORDER = new BlockPos(4, 0, 14), SHIP = new BlockPos(8, 0, 14),
            AUTO_ORDER = new BlockPos(10, 0, 14), AUTO_SHIP = new BlockPos(12, 0, 14), WATCHER = new BlockPos(-2, 0, 14), PLAQUE = new BlockPos(14, 0, 14), BEACON = new BlockPos(20, 0, 14),
            REMOTE = new BlockPos(22, 0, 14), FUSION = new BlockPos(24, 1, 11),
            HUB = new BlockPos(9, 0, WORK + 1), PORT = new BlockPos(3, 0, WORK + 1), DESK = new BlockPos(19, 0, WORK + 1);

    private void everything(ServerLevel l, ServerPlayer p) {
        String[] ids = {"comptoir", "stall", "terminal_commande", "shipping_terminal", "auto_order_terminal", "auto_shipping_terminal", "stock_watcher"};
        BlockPos[] at = {COUNTER, STALL, ORDER, SHIP, AUTO_ORDER, AUTO_SHIP, WATCHER};
        for (int i = 0; i < ids.length; i++) {
            block(l, at[i], "skyzer_beyond:" + ids[i]);
            if (l.getBlockEntity(at(at[i].getX(), 0, 14)) instanceof OwnedBlockEntity be) {
                be.setOwner(p);
            }
        }
        StallBlockEntity stall = tile(l, STALL);
        set(l, STALL.getX(), 0, 15, Blocks.CHEST.defaultBlockState());
        ChestBlockEntity chest = tile(l, STALL.south());
        chest.setItem(0, new ItemStack(Items.OAK_LOG, 64));
        chest.setItem(1, new ItemStack(Items.IRON_INGOT, 40));
        stall.rename("La réserve");
        stall.addOffer(new StallOffer(new ItemStack(Items.OAK_LOG), false, 16, 320, OfferMode.SELL));
        stall.addOffer(new StallOffer(new ItemStack(Items.IRON_INGOT), false, 8, 400, OfferMode.SELL));
        stall.addOffer(new StallOffer(new ItemStack(Items.WHEAT), false, 32, 150, OfferMode.BUY));

        for (String n : List.of("Lyra", "Orin")) {
            EconomyService.get(p.server).credit(FilmServer.bot(l, n).getUUID(), 500_000, TxType.REWARD, "film");
        }
        OrderService.create(FilmServer.bot(l, "Orin"), new ItemStack(Items.IRON_INGOT), false, 128, 250);
        OrderService.create(FilmServer.bot(l, "Lyra"), new ItemStack(Items.GOLD_INGOT), false, 64, 600);
        OrderService.create(p, new ItemStack(Items.OAK_LOG), false, 256, 40);
        MailService.get(p.server).deliver(p.getUUID(), Mail.create(MailKind.MESSAGE, "Lyra", Texts.tr("mail.message_from", "Lyra"),
                "Merci pour l'échange ! Voici les pommes dorées promises.", List.of(new ItemStack(Items.GOLDEN_APPLE, 3), new ItemStack(Items.NAME_TAG)), 1_500));
        MailService.get(p.server).deliver(p.getUUID(), Mail.create(MailKind.MESSAGE, "Orin", Texts.tr("mail.message_from", "Orin"),
                "Le pont est réparé, passe quand tu veux.", List.of(), 0));
        for (int i = 0; i < 4; i++) {
            CodexService.get(p.server).read(p, CodexItems.fragment("archives_skyzer", i));
        }
        DomainService domains = DomainService.get(p.server);
        LOG.info("[film] Domaine : {}", domains.create(p, l, at(BEACON.getX(), 0, 14), false).text().getString());
        domains.homesOf(p.getUUID()).stream().findFirst().ifPresent(d -> {
            LOG.info("[film] Parcelle : {}", DomainPlots.create(domains, p, d, at(-3, -1, 7), at(8, 7, 16), "La Boutique").text().getString());
            d.plots().values().stream().findFirst().ifPresent(q -> DomainPlots.offer(domains, p, d, q, Plot.Offer.RENT, 5_000, 4, 10_000));
        });
        String[] places = {"spawn", "marche", "observatoire", "jardins", "palais", "taverne"};
        int[] trip = {0, 1_000, 2_500, 2_500, 4_000, 0};
        for (int i = 0; i < places.length; i++) {
            WarpService.get().put(new Warp(places[i], TeleportTarget.of(p), new ItemStack(Items.EMERALD), Optional.empty(), Map.of(), trip[i], true));
        }
        stall.link(Direction.SOUTH);
        put(l, PLAQUE, ContractsContent.PLAQUE_ORDRE.get().defaultBlockState());
        // la Vigie, reliée au rail par le coin libre de la salle
        for (int z = WORK; z <= 15; z++) {
            set(l, 1, 0, z, WarehouseContent.CABLE.get().defaultBlockState());
        }
        for (int x = WATCHER.getX(); x < 1; x++) {
            set(l, x, 0, 15, WarehouseContent.CABLE.get().defaultBlockState());
        }

        Lot6Server.fusion(l, at(FUSION.getX(), 1, FUSION.getZ()));
        put(l, HUB, facing(WarehouseContent.HUB.get(), Direction.NORTH));
        set(l, PORT.getX(), 0, PORT.getZ(), facing(WarehouseContent.EXPORTER.get(), Direction.NORTH).setValue(PortBlock.TO, Direction.SOUTH));
        set(l, PORT.getX(), 0, PORT.getZ() + 1, Blocks.CHEST.defaultBlockState());
        put(l, DESK, facing(WarehouseContent.REGISTRAR.get(), Direction.NORTH));
        put(l, REMOTE, facing(WarehouseContent.REMOTE.get(), Direction.SOUTH));
        for (BlockPos q : List.of(HUB, PORT, DESK, REMOTE)) {
            this.<WarehouseBlockEntity>tile(l, q).setOwner(p);
        }
        this.<RemoteBlockEntity>tile(l, REMOTE).setEnergy(RemoteBlockEntity.CAPACITY);
        this.<PortBlockEntity>tile(l, PORT).choose(new ItemStack(Items.COPPER_INGOT));
        p.getInventory().add(new ItemStack(Items.IRON_SWORD));
    }

    /** Ouvre un écran par le serveur, le photographie, puis chacune de ses {@code entries} sous-pages. */
    private void screen(List<FilmStep> s, String name, int entries, BiConsumer<ServerLevel, ServerPlayer> how) {
        faire(s, "Discussion vidée", InterfacesScenario::quiet, 50);
        souple(s, name, mc -> server(mc, (l, p) -> {
            if (p.isSpectator()) {
                p.setGameMode(net.minecraft.world.level.GameType.CREATIVE); // ces écrans se refusent à un spectateur
            }
            long t = System.nanoTime();
            how.accept(l, p);
            LOG.info("[film] {} ouvert en {} ms", name, (System.nanoTime() - t) / 1_000_000);
        }), FilmActions::painted, 12_000, 2200);
        pages(s, name, entries);
        faire(s, "Écran refermé", mc -> mc.player.closeContainer(), 400);
    }

    /** Pareil, par un clic sur le bloc. */
    private void clicked(List<FilmStep> s, String name, BlockPos at, double back, int entries) {
        open(s, name, at, back);
        pages(s, name, entries);
        close(s);
        view(s, "Debout", false, 200);
    }

    private static void quiet(Minecraft mc) {
        mc.gui.getChat().clearMessages(false);
        mc.getToasts().clear();
    }

    /** La carte du Domaine : deux terres libres choisies à la souris, puis le tracé d'une Parcelle. */
    private void map(List<FilmStep> s) {
        souple(s, "La carte", mc -> server(mc, (l, p) -> DomainScreen.open(p, DomainService.get(p.server).homesOf(p.getUUID()).stream().findFirst().orElse(null))), FilmActions::painted, 12_000, 2200);
        faire(s, "Deux terres", mc -> page(mc, "(function(){var c=document.getElementById('map'),b=c.getBoundingClientRect(),n=0,go=function(t,x,y){c.dispatchEvent(new MouseEvent(t,{bubbles:true,clientX:x,clientY:y}))};"
                + "for(var d=0;d<220&&n<2;d+=14){var x=b.left+b.width/2+d,y=b.top+b.height/2;go('mousemove',x,y);if(c.style.cursor==='pointer'){go('mousedown',x,y);go('mouseup',x,y);n++;d+=14}}})()"), 1000);
        photo(s, "domaine-terres");
        faire(s, "Parcelles", mc -> page(mc, "document.querySelectorAll('.ents button')[3].click()"), 900);
        faire(s, "Nouvelle Parcelle", mc -> page(mc, "[].slice.call(document.querySelectorAll('button')).filter(function(e){return e.textContent==='Nouvelle Parcelle'})[0].click()"), 900);
        photo(s, "domaine-tracer");
        faire(s, "Carte refermée", mc -> mc.player.closeContainer(), 400);
    }

    private void pages(List<FilmStep> s, String name, int entries) {
        faire(s, name + ", cases", mc -> {
            quiet(mc);
            cells(mc);
        }, 50);
        photo(s, name);
        for (int i = 1; i < entries; i++) {
            nav(s, name + "-" + i, i);
        }
    }

    private void reading(List<FilmStep> s) {
        screen(s, "chroniques", 1, (l, p) -> BookActions.openBook(p));
        screen(s, "editeur", 1, (l, p) -> EditorActions.open(p));
        screen(s, "codex", 1, (l, p) -> CodexScreen.open(p));
        screen(s, "accueil", 1, (l, p) -> WelcomeScreen.open(p, null));
        screen(s, "enigme", 1, (l, p) -> LOG.info("[film] énigme : {}", Challenges.start(p, Quarter.MARKET, p.blockPosition())));
    }

    private void cards(List<FilmStep> s) {
        screen(s, "domaine", 5, (l, p) -> DomainScreen.open(p, DomainService.get(p.server).homesOf(p.getUUID()).stream().findFirst().orElse(null)));
        map(s);
        screen(s, "parcelle", 1, (l, p) -> PlotScreen.open(p));
        clicked(s, "vigie", WATCHER, 2.2, 1);
        screen(s, "taverne", 1, (l, p) -> TavernScreen.open(p, p.blockPosition()));
        screen(s, "rumeurs", 1, (l, p) -> RumorScreen.open(p, p.blockPosition()));
        screen(s, "pantheon", 4, (l, p) -> PantheonScreen.open(p, p.blockPosition()));
        screen(s, "kits", 1, (l, p) -> KitScreens.open(p, null));
        screen(s, "voyages", 1, (l, p) -> WarpScreen.open(p, null));
    }

    private void lists(List<FilmStep> s) {
        screen(s, "contrats", 3, (l, p) -> ContractsScreen.open(p, null));
        screen(s, "recompenses", 1, (l, p) -> DailyScreen.open(p, null));
        clicked(s, "ordre", PLAQUE, 2.2, 1);
        screen(s, "achats", 3, (l, p) -> OrderWebActions.open(p));
        screen(s, "etals", 1, (l, p) -> DirectoryWebActions.open(p));
        screen(s, "courrier", 2, (l, p) -> MailScreens.open(p));
        souple(s, "Les options", mc -> mc.setScreen(new SettingsScreen(null)), FilmActions::painted, 12_000, 2200);
        pages(s, "options", 1);
        faire(s, "Options refermées", mc -> mc.setScreen(null), 400);
    }

    private static com.google.gson.JsonObject look(String from) {
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        o.addProperty("item", "minecraft:iron_ingot");
        o.addProperty("from", from);
        return o;
    }

    /** L'inventaire et son tiroir, « Où le trouver », Échanger, et ce qui se voit par-dessus une page. */
    private void extras(List<FilmStep> s) {
        faire(s, "Sans bulles", InterfacesScenario::quiet, 100);
        faire(s, "En survie, pour voir le personnage", mc -> server(mc, (l, p) -> p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL)), 600);
        souple(s, "L'inventaire", mc -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)), mc -> mc.screen != null, 5_000, 1500);
        photo(s, "tiroir");
        faire(s, "Inventaire refermé", mc -> mc.player.closeContainer(), 400);
        faire(s, "De retour en spectateur", mc -> server(mc, (l, p) -> p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR)), 300);
        screen(s, "ou-trouver", 1, (l, p) -> WebActionRouter.open(p, "find", look("book")));
        screen(s, "ou-trouver-etals", 1, (l, p) -> WebActionRouter.open(p, "etals", look("")));
        souple(s, "echanger", mc -> server(mc, (l, p) -> {
            TradeService.get(p.server).request(FilmServer.bot(l, "Orin"), p);
            WebActionRouter.open(p, "trades", new com.google.gson.JsonObject());
        }), FilmActions::painted, 12_000, 2200);
        pages(s, "echanger", 1);
        faire(s, "Un message et un coup", mc -> server(mc, (l, p) -> {
            p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Orin : le pont est réparé, passe quand tu veux."));
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            p.setHealth(9);
        }), 700);
        photo(s, "par-dessus");
        faire(s, "Guéri", mc -> server(mc, (l, p) -> {
            p.setHealth(p.getMaxHealth());
            p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        }), 300);
        faire(s, "Écran refermé", mc -> mc.player.closeContainer(), 400);
        souple(s, "Les alertes", mc -> mc.setScreen(new fr.eriniumgroup.skyzer.client.toast.AlertsScreen()), FilmActions::painted, 12_000, 2200);
        pages(s, "alertes", 1);
        faire(s, "Alertes refermées", mc -> mc.setScreen(null), 400);
    }

    private void trade(List<FilmStep> s) {
        clicked(s, "comptoir", COUNTER, 2.2, 3);
        screen(s, "comptoir-editeur", 2, (l, p) -> ShopEditorHandlers.open(p, null));
        clicked(s, "etal", STALL, 2.2, 3);
        clicked(s, "terminal", ORDER, 2.2, 3);
        clicked(s, "expedition", SHIP, 2.2, 2);
        clicked(s, "terminal-auto", AUTO_ORDER, 2.2, 3);
        clicked(s, "expedition-auto", AUTO_SHIP, 2.2, 2);
    }

    private void machines(List<FilmStep> s) {
        faire(s, "Devant le noyau", mc -> aim(mc, abs(FUSION.getX() + .5, 1.62, FUSION.getZ() - 2), abs(FUSION.getX() + .5, 1.5, FUSION.getZ() + .5)), 900);
        souple(s, "fusion", mc -> useBlock(mc, at(FUSION.getX(), 1, FUSION.getZ())), FilmActions::painted, 12_000, 2200);
        pages(s, "fusion", 1);
        faire(s, "Fusion refermée", mc -> mc.player.closeContainer(), 400);
        screen(s, "echange", 1, (l, p) -> {
            ServerPlayer lyra = FilmServer.bot(l, "Lyra");
            lyra.teleportTo(l, p.getX() + 1, p.getY(), p.getZ(), 0, 0);
            TradeService t = TradeService.get(p.server);
            t.request(lyra, p);
            t.accept(p, lyra);
            lyra.containerMenu.getSlot(0).set(new ItemStack(Items.DIAMOND, 4));
            lyra.containerMenu.getSlot(1).set(new ItemStack(Items.ENDER_PEARL, 8));
            t.setMoney(lyra, "25");
        });
        for (String c : List.of("trash", "invsee Lyra")) {
            souple(s, c, mc -> cmd(mc, c), FilmActions::painted, 12_000, 2200);
            pages(s, c.equals("trash") ? "poubelle" : "inventaire-joueur", 1);
            faire(s, "Refermé", mc -> mc.player.closeContainer(), 400);
        }
        screen(s, "combinaison", 1, (l, p) -> SpaceEquipmentMenu.open(p));
    }

    private void store(List<FilmStep> s) {
        clicked(s, "panneau", PANEL, 2.6, 7);
        clicked(s, "hub", HUB, 2.6, 4);
        clicked(s, "port", PORT, -1.4, 1);
        clicked(s, "enregistreur", DESK, 2.6, 1);
        clicked(s, "terminal-distant", REMOTE, 2.2, 2);
        clicked(s, "cartes", CARDS, 2.6, 3);
        clicked(s, "station", new BlockPos(TABLE_1, 0, WORK + 1), 2.6, 2);
        clicked(s, "sortie", new BlockPos(OUT, 0, WORK + 1), 2.6, 1);
    }
}
