package fr.eriniumgroup.skyzer.dev;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.client.codex.DailyClientState;
import fr.eriniumgroup.skyzer.client.screens.debug.ClientDebugSummary;
import fr.eriniumgroup.skyzer.client.screens.debug.SkyzerDebugHud;
import fr.eriniumgroup.skyzer.client.screens.title.SkyzerTitleScreen;
import fr.eriniumgroup.skyzer.codex.CodexFragmentItem;
import fr.eriniumgroup.skyzer.codex.ResonanceCompassItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;

/**
 * M9 et M10 en jeu : accueil avant connexion, F3 en cartes, Codex (fragments trouvés puis lus, collection et
 * récompense), Boussole de résonance, Autel et récompense de connexion ; en fin, avatars et cadres dans l'échange.
 * Chaque étape attend l'effet de la précédente : un écran ou un message qui manque arrête le film au bout de 90 s.
 * Les données viennent de {@link FilmServer} ({@code /skzfilm}).
 * Commande : {@code film.ps1 -Jalon lot5 -ArgsGradle '-PsansOptionnels'}.
 */
final class Lot5Scenario implements FilmScenario {

    private static final String K = "skyzer_beyond.";

    /** Index des fragments déjà lus pendant le film : de quoi choisir le suivant dans la barre rapide. */
    private final Set<Integer> lus = new HashSet<>();
    private int enCours = -1;

    @Override
    public String id() {
        return "lot5";
    }

    @Override
    public boolean login() {
        return true;
    }

    @Override
    public boolean titre() {
        return true;
    }

    @Override
    public boolean toasts() {
        return true;
    }

    private static FilmStep etape(String legende, Consumer<Minecraft> action) {
        return FilmStep.of(legende, action).show(FilmActions::screenName);
    }

    private static void attendre(List<FilmStep> s, String legende, Predicate<Minecraft> condition, int holdMs) {
        s.add(etape(legende, mc -> {}).until(condition).hold(holdMs));
    }

    /** Étape préparée par le serveur : attend son accusé. */
    private static void serveur(List<FilmStep> s, String legende, String etape, int holdMs) {
        s.add(etape(legende, mc -> {
            FilmAcks.expect(etape);
            cmd(mc, "skzfilm " + etape);
        }).until(mc -> FilmAcks.received(etape)).hold(holdMs));
    }

    private static void fermer(List<FilmStep> s) {
        s.add(etape("Échap", mc -> {
            if (mc.screen != null) {
                keyOnScreen(mc, 256);
            }
        }).until(mc -> mc.screen == null).hold(700));
    }

    private static void tchat(List<FilmStep> s, String legende, int holdMs) {
        s.add(etape(legende, mc -> mc.setScreen(new ChatScreen(""))).hold(holdMs));
        fermer(s);
    }

    private static void aller(List<FilmStep> s, String legende, double x, double z, float yaw, float pitch, int holdMs) {
        s.add(etape(legende, mc -> tpLook(mc, x, -60, z, yaw, pitch)).hold(holdMs));
    }

    /** Message du mod attendu dans le tchat, reconnu à sa clé de traduction. */
    private static boolean message(String key) {
        return FilmAcks.received("key:" + K + key);
    }

    private static void oublier(String key) {
        FilmAcks.expect("key:" + K + key);
    }

    /** Valeur d'un chemin « a.b.c » dans l'état de la page ouverte, ou chaîne vide. */
    private static String etat(Minecraft mc, String path) {
        JsonElement e = pageState(mc);
        for (String key : path.split("\\.")) {
            if (!(e instanceof JsonObject o) || !o.has(key)) {
                return "";
            }
            e = o.get(key);
        }
        return e.isJsonPrimitive() ? e.getAsString() : e.toString();
    }

    /** Écran web du mod voulu, page peinte. */
    private static boolean page(Minecraft mc, String id) {
        return webScreenIs(mc, id) && painted(mc);
    }

    /**
     * Clic dans la page, vérifié par la page elle-même : si l'élément manque ou si le clic n'a pas eu l'effet attendu,
     * la page se ferme, et l'étape suivante (qui exige l'écran) fait échouer le film.
     */
    private static void clic(List<FilmStep> s, String legende, String id, String element, String effet, int holdMs) {
        // la page se redessine juste après le clic : son effet se regarde un peu plus tard
        s.add(etape(legende, mc -> FilmActions.page(mc, "(function(){var e=" + element + ";if(e){e.click();}"
                + "setTimeout(function(){if(!e||!(" + effet + ")){Kit.send('kit:close',{});}},250);})()")).hold(holdMs));
        attendre(s, legende, mc -> webScreenIs(mc, id), 300);
    }

    @Override
    public List<FilmStep> steps() {
        List<FilmStep> s = new ArrayList<>();
        accueil(s);
        entree(s);
        f3(s);
        codex(s);
        boussole(s);
        connexionQuotidienne(s);
        cadres(s);
        return s;
    }

    // ---------------------------------------------------------------- M10

    private static void accueil(List<FilmStep> s) {
        attendre(s, "M10 : l'accueil Skyzer, avant toute connexion",
                mc -> mc.level == null && mc.screen instanceof SkyzerTitleScreen && painted(mc), 8000);
    }

    private static void entree(List<FilmStep> s) {
        // le libellé « Connexion au monde » est celui que film.ps1 reconnaît pour refaire un passage
        s.add(etape("Connexion au monde", FilmActions::connect)
                .until(mc -> mc.level != null && mc.player != null).hold(6000));
        s.add(etape("Accueil du staff : fermé", mc -> {
            if (mc.screen != null) {
                keyOnScreen(mc, 256);
            }
        }).until(mc -> mc.screen == null).hold(800));
        s.add(etape("À la connexion : la récompense du jour est rappelée", mc -> mc.setScreen(new ChatScreen("")))
                .until(mc -> message("daily.reminder")).hold(4000));
        fermer(s);
    }

    private static void f3(List<FilmStep> s) {
        aller(s, "Place au chantier", 3.5, 399.5, 0, 25, 2000);
        serveur(s, "Décor, joueurs seconds, monde au calme", "monde", 300);
        serveur(s, "Poches vidées", "calme", 1500);
        s.add(etape("Un peu d'argent", mc -> {
            mc.getToasts().clear();
            cmd(mc, "eco give Dev 1000");
        }).hold(2000));
        s.add(etape("F3 en cartes : position, monde, cible, carte Skyzer", mc -> mc.options.renderDebug = true)
                .until(mc -> ClientDebugSummary.latest().isPresent() && cartesActives()).hold(9000));
        s.add(etape("F3 : le même, en regardant ailleurs", mc -> tpLook(mc, 3.5, -60, 399.5, 90, 5)).hold(5000));
        s.add(etape("F3 fermé", mc -> mc.options.renderDebug = false).hold(800));
    }

    /** Faux : le dessin des cartes a levé une erreur et le F3 de Minecraft a repris la main. */
    private static boolean cartesActives() {
        try {
            var broken = SkyzerDebugHud.class.getDeclaredField("broken");
            broken.setAccessible(true);
            return !broken.getBoolean(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("état des cartes F3 illisible : " + e, e);
        }
    }

    // ---------------------------------------------------------------- M9 : Codex

    private void codex(List<FilmStep> s) {
        serveur(s, "Deux coffres de donjon (fragment forcé à 100 % pour le film)", "butin", 300);
        trouver(s, Lot5Plan.COFFRE_1, 3.5);
        lire(s, "Lecture : le fragment entre au Codex", 10_000);
        fermer(s);
        trouver(s, Lot5Plan.COFFRE_2, 7.5);
        lire(s, "Un deuxième fragment", 8000);
        fermer(s);
        serveur(s, "Les trois autres fragments, remis directement", "fragments", 1500);
        lire(s, "Troisième fragment", 7000);
        fermer(s);
        lire(s, "Quatrième fragment", 7000);
        fermer(s);
        lire(s, "Dernier fragment : la collection est complète", 8000);
        attendre(s, "5 / 5, récompense donnée", mc -> page(mc, "codex")
                && etat(mc, "collections." + Lot5Plan.COLLECTION + ".rewarded").equals("true")
                && message("codex.collection.complete"), 1500);
        clic(s, "La page de lore débloquée", "codex", "document.querySelectorAll('.lead .tile')[5]",
                "document.querySelectorAll('.lead .tile')[5].classList.contains('on')", 9000);
        clic(s, "La récompense de la collection", "codex", "document.querySelector('.card .rows')",
                "document.querySelector('.card .rows .row')", 7000);
        fermer(s);
        tchat(s, "Collection complète, annoncée dans le tchat", 4000);
        s.add(etape("Le plan reçu en récompense", mc -> tenir(mc, "skyzer_beyond:codex_plan"))
                .until(mc -> mc.player.getMainHandItem().is(item("skyzer_beyond:codex_plan"))).hold(2500));
        s.add(etape("Clic droit : le plan donne l'amélioration de Messager",
                mc -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND))
                .until(mc -> has(mc, "skyzer_beyond:messenger_speed_upgrade_1")).hold(3500));
    }

    private void trouver(List<FilmStep> s, BlockPos coffre, double x) {
        aller(s, "Un coffre de donjon", x, 401.5, 0, 30, 2000);
        s.add(etape("Un fragment du Codex dans le coffre", mc -> {
            select(mc, "minecraft:air");
            useBlock(mc, coffre);
        }).until(mc -> mc.screen instanceof ContainerScreen && caseFragment(mc) >= 0).hold(4000));
        s.add(etape("Le fragment est pris", mc -> mc.gameMode.handleInventoryMouseClick(
                mc.player.containerMenu.containerId, caseFragment(mc), 0, ClickType.QUICK_MOVE, mc.player))
                .until(mc -> fragmentNonLu(mc) >= 0).hold(1500));
        fermer(s);
    }

    private static int caseFragment(Minecraft mc) {
        var menu = mc.player.containerMenu;
        // les cases du coffre précèdent les 36 cases du joueur
        for (int i = 0; i < menu.slots.size() - 36; i++) {
            if (CodexFragmentItem.ref(menu.slots.get(i).getItem()).isPresent()) {
                return i;
            }
        }
        return -1;
    }

    private int fragmentNonLu(Minecraft mc) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().items.get(i);
            var ref = CodexFragmentItem.ref(stack);
            if (ref.isPresent() && !lus.contains(ref.get().index())) {
                return i;
            }
        }
        return -1;
    }

    private void lire(List<FilmStep> s, String legende, int holdMs) {
        s.add(etape("Fragment en main", mc -> {
            int slot = fragmentNonLu(mc);
            if (slot < 0) {
                throw new IllegalStateException("aucun fragment non lu dans la barre rapide");
            }
            mc.player.getInventory().selected = slot;
            enCours = CodexFragmentItem.ref(mc.player.getMainHandItem()).orElseThrow().index();
        }).hold(1500));
        s.add(etape(legende, mc -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND))
                .until(mc -> {
                    boolean lu = page(mc, "codex") && etat(mc, "fragments." + enCours + ".read").equals("true");
                    if (lu) {
                        lus.add(enCours);
                    }
                    return lu;
                }).hold(holdMs));
    }

    private static void tenir(Minecraft mc, String itemId) {
        if (!has(mc, itemId)) {
            throw new IllegalStateException("objet absent de l'inventaire : " + itemId);
        }
        select(mc, itemId);
    }

    // ---------------------------------------------------------------- M9 : Boussole

    private static void boussole(List<FilmStep> s) {
        aller(s, "La Boussole de résonance", 12.5, 396.5, 0, 15, 2000);
        serveur(s, "Une Boussole en main", "boussole", 500);
        s.add(etape("Boussole en main", mc -> tenir(mc, "skyzer_beyond:resonance_compass"))
                .until(mc -> mc.player.getMainHandItem().is(item("skyzer_beyond:resonance_compass"))).hold(2000));
        s.add(etape("Sans arène connue : la boussole reste muette", mc -> {
            oublier("codex.compass.silent");
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        }).until(mc -> message("codex.compass.silent")).hold(6500));
        serveur(s, "Cible d'essai à l'est (les vraies arènes arrivent avec M15)", "cible", 500);
        s.add(etape("Cible d'essai : distance arrondie, aiguille vers elle", mc -> {
            oublier("codex.compass.found");
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        }).until(mc -> message("codex.compass.found")
                && ResonanceCompassItem.target(mc.player.getMainHandItem()) != null).hold(5000));
        aller(s, "Face à l'est : l'aiguille pointe devant", 12.5, 396.5, -90, 15, 4500);
        aller(s, "Face à l'ouest : l'aiguille pointe derrière", 12.5, 396.5, 90, 15, 4500);
    }

    // ---------------------------------------------------------------- M9 : Autel et connexion

    private static void connexionQuotidienne(List<FilmStep> s) {
        aller(s, "L'Autel des récompenses", 17.5, 401.0, 0, 20, 2000);
        serveur(s, "Pose de l'Autel", "autel", 300);
        s.add(etape("L'Autel est « prêt » : une récompense attend", mc -> select(mc, "minecraft:air"))
                .until(mc -> blockIs(mc, Lot5Plan.AUTEL, "skyzer_beyond:autel_recompenses")
                        && DailyClientState.claimable()).hold(6000));
        s.add(etape("/daily : la récompense du jour et le cycle", mc -> cmd(mc, "daily"))
                .until(mc -> page(mc, "daily") && etat(mc, "claimable").equals("true")).hold(7000));
        fermer(s);
        s.add(etape("Clic sur l'Autel : le même écran", mc -> useBlock(mc, Lot5Plan.AUTEL))
                .until(mc -> page(mc, "daily") && etat(mc, "claimable").equals("true")).hold(2500));
        s.add(etape("Réclamer", mc -> {
            oublier("daily.received");
            FilmActions.page(mc, "document.querySelector('.go').click()");
        }).until(mc -> etat(mc, "claimedToday").equals("true") && message("daily.received")).hold(1200));
        fermer(s);
        attendre(s, "Récompense reçue : l'Autel s'apaise", mc -> !DailyClientState.claimable(), 4500);
        s.add(etape("/daily de nouveau : déjà réclamée, bouton éteint", mc -> cmd(mc, "daily"))
                .until(mc -> page(mc, "daily") && etat(mc, "claimedToday").equals("true")
                        && etat(mc, "claimable").equals("false")).hold(6000));
        fermer(s);
        s.add(etape("/daily claim : deuxième tentative", mc -> {
            oublier("daily.already");
            cmd(mc, "daily claim");
        }).until(mc -> message("daily.already")).hold(800));
        tchat(s, "Deuxième réclamation refusée", 5000);
    }

    // ---------------------------------------------------------------- avatar et cadre

    private static void cadres(List<FilmStep> s) {
        aller(s, "Avatars et cadres de profil", 3.5, 396.5, 0, 5, 1500);
        serveur(s, "Cadre des Étoiles pour Dev, de la Sève pour Lyra", "cadres", 500);
        serveur(s, "Lyra demande un échange", "demande", 1000);
        s.add(etape("L'échange : chaque tête avec son cadre", mc -> cmd(mc, "trade accept Lyra"))
                .until(mc -> page(mc, "trade") && etat(mc, "me.avatar.frame").equals("etoiles")
                        && etat(mc, "partner.avatar.frame").equals("seve")).hold(6000));
        fermer(s);
    }
}
