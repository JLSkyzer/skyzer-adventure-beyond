package fr.eriniumgroup.skyzer.dev;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

/** Vraies actions de joueur et lectures du monde client, pour les scénarios. */
public final class FilmActions {

    private FilmActions() {}

    /** Commande tapée par le joueur (le serveur la valide comme toute commande). */
    public static void cmd(Minecraft mc, String command) {
        mc.player.connection.sendCommand(command);
    }

    public static Item item(String id) {
        return ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
    }

    public static Block block(String id) {
        return ForgeRegistries.BLOCKS.getValue(new ResourceLocation(id));
    }

    public static boolean has(Minecraft mc, String itemId) {
        Item it = item(itemId);
        for (var s : mc.player.getInventory().items) {
            if (s.is(it)) {
                return true;
            }
        }
        return false;
    }

    /** Sélectionne dans la barre rapide la case qui contient l'objet (comme le joueur le ferait à la molette). */
    public static void select(Minecraft mc, String itemId) {
        Item it = item(itemId);
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().items.get(i).is(it)) {
                mc.player.getInventory().selected = i;
                return;
            }
        }
    }

    public static boolean blockIs(Minecraft mc, BlockPos pos, String id) {
        return mc.level.getBlockState(pos).getBlock() == block(id);
    }

    public static boolean air(Minecraft mc, BlockPos pos) {
        return mc.level.getBlockState(pos).isAir();
    }

    /** Clic droit sur la face du dessus d'un bloc (pose d'un bloc au-dessus). */
    public static void placeOnTop(Minecraft mc, BlockPos support) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(support).add(0, 0.5, 0), Direction.UP, support, false);
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
    }

    public static void sneak(Minecraft mc, boolean down) {
        mc.options.keyShift.setDown(down);
    }

    /** Maintient (ou relâche) le clic gauche : la vraie voie du joueur, avec le viseur sur le bloc. */
    public static void attack(Minecraft mc, boolean down) {
        mc.options.keyAttack.setDown(down);
    }

    /** Un clic gauche d'un seul tick. */
    public static void click(Minecraft mc) {
        mc.options.keyAttack.setDown(true);
        mc.tell(() -> {});
    }

    /** Place le joueur et sa vue par commande serveur (le film ne triche pas sur ce qu'il prouve). */
    public static void tpLook(Minecraft mc, double x, double y, double z, float yaw, float pitch) {
        cmd(mc, String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
    }

    /** Clic gauche de souris à un point de la fenêtre (pixels réels) sur l'écran ouvert : press puis release. */
    public static void clickAt(Minecraft mc, double pixelX, double pixelY) {
        double g = mc.getWindow().getGuiScale();
        double x = pixelX / g, y = pixelY / g;
        net.minecraft.client.gui.screens.Screen sc = mc.screen;
        if (sc != null) {
            sc.mouseMoved(x, y);
            sc.mouseClicked(x, y, 0);
            sc.mouseReleased(x, y, 0);
        }
    }

    /** Touche pressée sur l'écran ouvert (code GLFW), puis relâchée. */
    public static void keyOnScreen(Minecraft mc, int glfwKey) {
        net.minecraft.client.gui.screens.Screen sc = mc.screen;
        if (sc != null) {
            int scan = org.lwjgl.glfw.GLFW.glfwGetKeyScancode(glfwKey);
            sc.keyPressed(glfwKey, scan, 0);
            sc.keyReleased(glfwKey, scan, 0);
        }
    }

    /** Texte tapé dans la page de l'écran ouvert, caractère par caractère. */
    public static void typeOnScreen(Minecraft mc, String text) {
        if (mc.screen != null) {
            for (char c : text.toCharArray()) {
                mc.screen.charTyped(c, 0);
            }
        }
    }

    public static boolean screenIs(Minecraft mc, String simpleName) {
        return mc.screen != null && mc.screen.getClass().getSimpleName().equals(simpleName);
    }

    /** Se (re)connecte au serveur du film : quitte le monde courant s'il y en a un. */
    public static void connect(Minecraft mc) {
        if (mc.level != null) {
            mc.level.disconnect();
            mc.clearLevel(new net.minecraft.client.gui.screens.TitleScreen());
        }
        String adresse = "127.0.0.1:" + System.getProperty("skyzer.film.port", "25565");
        net.minecraft.client.gui.screens.ConnectScreen.startConnecting(new net.minecraft.client.gui.screens.TitleScreen(), mc,
                net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(adresse),
                new net.minecraft.client.multiplayer.ServerData("film", adresse, false), false);
    }

    public static String screenName(Minecraft mc) {
        if (mc.screen == null) {
            return mc.level == null ? "aucun (hors monde)" : "aucun (en jeu)";
        }
        String n = mc.screen.getClass().getSimpleName();
        return mc.screen instanceof net.minecraft.client.gui.screens.DisconnectedScreen ? n + " : " + mc.screen.getTitle().getString() : n;
    }

    /** Clic droit sur un bloc (ouvre son interface), comme le joueur. */
    public static void useBlock(Minecraft mc, BlockPos pos) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
    }

    /** Clic droit sur la façade d'un bloc, dans son quart haut gauche. */
    public static void useFront(Minecraft mc, BlockPos pos, Direction front) {
        Vec3 left = Vec3.atLowerCornerOf(front.getClockWise().getNormal()).scale(.25), out = Vec3.atLowerCornerOf(front.getNormal()).scale(.5);
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos).add(left).add(out).add(0, .25, 0), front, pos, false));
    }

    /** Maj+clic sur toutes les piles dont l'identifiant d'objet commence par le préfixe (menu ouvert). */
    public static void quickMove(Minecraft mc, String idPrefix) {
        var menu = mc.player.containerMenu;
        for (int i = 0; i < menu.slots.size(); i++) {
            var st = menu.slots.get(i).getItem();
            if (!st.isEmpty() && (i > 0 || !(menu.slots.get(0) instanceof net.minecraft.world.inventory.ResultSlot)) && net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(st.getItem()).toString().startsWith(idPrefix)) {
                mc.gameMode.handleInventoryMouseClick(menu.containerId, i, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE, mc.player);
            }
        }
    }

    /** Exécute un script dans la page web de l'écran ouvert (clics sur les éléments de la page : le DOM réagit comme à la souris). */
    public static void page(Minecraft mc, String js) {
        try {
            Object host = host(mc);
            java.lang.reflect.Field v = host.getClass().getDeclaredField("view");
            v.setAccessible(true);
            ((fr.eriniumgroup.skyzer.client.web.WebView) v.get(host)).run(js);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            throw new IllegalStateException("page web introuvable : " + ex, ex);
        }
    }

    /**
     * Gestes dans la page, un tous les 250 ms, comme au banc d'essai : « sélecteur » clique, « 3@sélecteur » clique le quatrième,
     * « sélecteur::texte » celui qui porte ce texte ou montre cet objet, « sélecteur>>texte » écrit dans un champ.
     */
    public static void act(Minecraft mc, String... steps) {
        page(mc, """
                (function next(l){if(!l.length){return;}
                var s=l.shift(),w=s.split('>>'),n=w[0].split('::'),i=/^(\\d+)@/.exec(n[0]),said=function(e){return (e._item&&e._item.name||e.textContent).toLowerCase();};
                var a=[].slice.call(document.querySelectorAll(n[0].replace(/^\\d+@/,'')));
                if(n.length>1){a=a.filter(function(e){return said(e).indexOf(n[1].toLowerCase())>=0;}).sort(function(x,y){return said(x).length-said(y).length;});}
                var e=a[i?+i[1]:0];
                if(!e){console.error('[film] introuvable : '+s);}
                else if(w.length>1){e.focus();e.value=w[1];['input','change'].forEach(function(t){e.dispatchEvent(new Event(t,{bubbles:true}));});}
                else{e.click();}
                setTimeout(function(){next(l);},250);})(%s);""".formatted(new com.google.gson.Gson().toJson(steps)));
    }

    /** Texte d'une clé du mod, dans la langue du film. */
    public static String said(String key, Object... args) {
        return net.minecraft.client.resources.language.I18n.get("skyzer_beyond." + key, args);
    }

    /** L'hôte de page de l'écran ouvert, ou {@code null} si ce n'est pas un écran web. */
    private static fr.eriniumgroup.skyzer.client.web.WebPageHost host(Minecraft mc) {
        for (Class<?> c = mc.screen == null ? null : mc.screen.getClass(); c != null; c = c.getSuperclass()) {
            try {
                java.lang.reflect.Field f = c.getDeclaredField("host");
                f.setAccessible(true);
                return (fr.eriniumgroup.skyzer.client.web.WebPageHost) f.get(mc.screen);
            } catch (NoSuchFieldException ignored) {
                // classe parente suivante
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("page web introuvable : " + e, e);
            }
        }
        return null;
    }

    public static boolean webScreenIs(Minecraft mc, String id) {
        return mc.screen instanceof fr.eriniumgroup.skyzer.client.web.WebStateScreen s && s.screenId().equals(id);
    }

    /** Vrai si l'écran ouvert est une page web qui a peint au moins une image. */
    public static boolean painted(Minecraft mc) {
        var host = host(mc);
        return host != null && host.painted();
    }

    /** État que le serveur a donné à la page ouverte ; vide sans page ou sans état. */
    public static com.google.gson.JsonElement pageState(Minecraft mc) {
        var host = host(mc);
        if (host == null) {
            return new com.google.gson.JsonObject();
        }
        try {
            java.lang.reflect.Field f = host.getClass().getDeclaredField("state");
            f.setAccessible(true);
            Object state = f.get(host);
            return state == null ? new com.google.gson.JsonObject() : (com.google.gson.JsonElement) state;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("état de page introuvable : " + e, e);
        }
    }

    public static boolean inDimension(Minecraft mc, String path) {
        return mc.level != null && mc.level.dimension().location().getPath().equals(path);
    }
}
