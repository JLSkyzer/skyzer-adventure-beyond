package fr.eriniumgroup.skyzer.dev;

import earth.terrarium.adastra.client.screens.PlanetsScreen;
import fr.eriniumgroup.skyzer.client.space.EquipmentTabButton;
import fr.eriniumgroup.skyzer.space.equipment.EquipmentSlotKind;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;
import static fr.eriniumgroup.skyzer.dev.FilmKit.*;

/**
 * M16 en jeu : onglet Équipement spatial, apparence, parachute, propulseur, combinaison de Fusion, fusée de rang 5,
 * système Skyzer, atterrissage sur la Lune, oxygène, faune, avant-poste, épave et pluie de météores. Monde plat pour
 * l'Overworld ; la Lune a son propre générateur. {@code space.enabled} n'est mis que dans la config de ce film.
 * Commande : {@code film.ps1 -Jalon lot8 -ArgsGradle '-PsansOptionnels'}.
 */
final class Lot8Scenario implements FilmScenario {

    private static final Logger LOG = LogManager.getLogger("skyzer-film");
    private static final String S = "skyzer_beyond:";
    private static final BlockPos BASE = new BlockPos(600, -60, 600);
    private static final BlockPos PAS = new BlockPos(640, -61, 640);

    private double hauteurMax;

    @Override
    public String id() {
        return "lot8";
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
    public List<FilmStep> steps() {
        List<FilmStep> s = new ArrayList<>();
        s.add(etape("Connexion au monde", FilmActions::connect)
                .until(mc -> mc.level != null && mc.player != null).hold(5000));
        faire(s, "Accueil du staff : fermé", mc -> {
            if (mc.screen != null) {
                keyOnScreen(mc, 256);
            }
        }, 800);
        serveur(s, "M16 : espace activé pour ce seul film", "l8_monde", 800);
        equipement(s);
        mobilite(s);
        fusee(s);
        lune(s);
        return s;
    }

    private static String vie(Minecraft mc) {
        return String.format(Locale.ROOT, "vie %.0f / %.0f   altitude %.1f", mc.player.getHealth(),
                mc.player.getMaxHealth(), mc.player.getY());
    }

    private static boolean ecran(Minecraft mc) {
        return screenIs(mc, "SpaceEquipmentScreen") && painted(mc);
    }

    private static void ouvrirEquipement(List<FilmStep> s, String legende) {
        faire(s, "Inventaire : l'onglet Équipement spatial est en haut à droite",
                mc -> mc.setScreen(new InventoryScreen(mc.player)), 2500);
        souple(s, legende, mc -> {
            if (mc.screen != null) {
                for (var w : mc.screen.children()) {
                    if (w instanceof EquipmentTabButton b) {
                        b.onPress();
                        return;
                    }
                }
            }
            LOG.warn("[film] CONSTAT onglet Équipement spatial absent de l'inventaire");
        }, Lot8Scenario::ecran, 20_000, 2500);
    }

    /** Maj+clic sur la pile de l'inventaire (cases après l'équipement) dont l'objet est {@code id}. */
    private static void ranger(Minecraft mc, String id) {
        var menu = mc.player.containerMenu;
        for (int i = EquipmentSlotKind.SIZE; i < menu.slots.size(); i++) {
            var st = menu.slots.get(i).getItem();
            if (!st.isEmpty() && ForgeRegistries.ITEMS.getKey(st.getItem()).toString().equals(id)) {
                mc.gameMode.handleInventoryMouseClick(menu.containerId, i, 0, ClickType.QUICK_MOVE, mc.player);
                return;
            }
        }
        LOG.warn("[film] CONSTAT objet absent de l'inventaire : {}", id);
    }

    private static void fermer(List<FilmStep> s) {
        faire(s, "Échap", mc -> keyOnScreen(mc, 256), 400);
    }

    private static void equipement(List<FilmStep> s) {
        vue(s, "M16 : l'équipement spatial", BASE.getX() + 0.5, BASE.getY(), BASE.getZ() + 0.5,
                new Vec3(BASE.getX() + 0.5, BASE.getY() + 1.6, BASE.getZ() + 10), 800);
        serveur(s, "Netherite sur le dos ; combinaison, masque, harnais, réservoirs, modules en poche", "l8_equiper", 1500);
        ouvrirEquipement(s, "L'écran Équipement spatial");
        String[] objets = {"ad_astra:space_helmet", "ad_astra:space_suit", "ad_astra:space_pants",
                "ad_astra:space_boots", S + "oxygen_mask", S + "oxygen_harness", S + "oxygen_tank", S + "oxygen_tank",
                S + "parachute_module", S + "thermal_padding_module"};
        for (String o : objets) {
            faire(s, "Maj+clic : chaque pièce va dans sa case", mc -> ranger(mc, o), 700);
        }
        faire(s, "Respiration assurée, durée d'oxygène, froid et chaleur", mc -> {}, 3500);
        fermer(s);
        faire(s, "Sur le joueur : masque et harnais par-dessus la combinaison", mc -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            mc.player.setYRot(0);
            mc.player.setXRot(5);
        }, 3500);
        faire(s, "De trois quarts", mc -> mc.player.setYRot(45), 2000);
        faire(s, "De dos : les réservoirs", mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK), 2500);
        faire(s, "Vue à la première personne", mc -> mc.options.setCameraType(CameraType.FIRST_PERSON), 300);
        ouvrirEquipement(s, "Retour à l'écran Équipement");
        faire(s, "Bouton Apparence : montrer l'armure à la place de la combinaison",
                mc -> page(mc, "document.getElementById('look').click()"), 2500);
        fermer(s);
        faire(s, "Apparence Armure : la netherite est affichée, la combinaison protège toujours", mc -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            mc.player.setYRot(20);
            mc.player.setXRot(5);
        }, 3500);
        faire(s, "Vue à la première personne", mc -> mc.options.setCameraType(CameraType.FIRST_PERSON), 300);
        ouvrirEquipement(s, "Retour à la combinaison");
        faire(s, "Apparence Combinaison", mc -> page(mc, "document.getElementById('look').click()"), 1500);
        fermer(s);
    }

    private static void deprès(List<FilmStep> s, String legende, String id) {
        souple(s, legende, mc -> {
            LivingEntity e = proche(mc, S + id);
            if (e != null) {
                Vec3 d = mc.player.position().subtract(e.position()).multiply(1, 0, 1).normalize();
                Vec3 at = e.position().add(d.scale(2.8));
                tpLook(mc, at.x, e.getY(), at.z, lacet(-d.x, -d.z), 8);
            } else {
                LOG.warn("[film] CONSTAT créature absente : {}", id);
            }
        }, mc -> proche(mc, S + id) != null, 3000, 2500);
    }

    private static void saut(List<FilmStep> s, String legende, boolean appui, int ms) {
        s.add(etape(legende, mc -> mc.options.keyJump.setDown(appui)).show(Lot8Scenario::vie).hold(ms));
    }

    private void mobilite(List<FilmStep> s) {
        faire(s, "Parachute : le joueur regarde de dos", mc -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.player.setYRot(0);
            mc.player.setXRot(15);
        }, 800);
        serveur(s, "Lâché de 60 blocs avec le module parachute", "l8_haut", 200);
        souple(s, "Le parachute s'ouvre : chute lente, atterrissage sans dégât", mc -> {},
                mc -> mc.player.onGround(), 20_000, 2000, Lot8Scenario::vie);
        serveur(s, "Module propulseur, énergie pleine", "l8_propulseur", 800);
        saut(s, "Propulseur : saut maintenu, il monte", true, 5000);
        saut(s, "Propulseur : lâché", false, 600);
        saut(s, "Propulseur : brèves poussées pour freiner la descente", true, 900);
        saut(s, "Propulseur : brèves poussées pour freiner la descente", false, 700);
        saut(s, "Propulseur : brèves poussées pour freiner la descente", true, 900);
        saut(s, "Propulseur : brèves poussées pour freiner la descente", false, 700);
        saut(s, "Propulseur : brèves poussées pour freiner la descente", true, 900);
        saut(s, "Propulseur : brèves poussées pour freiner la descente", false, 200);
        souple(s, "Retour au sol", mc -> {}, mc -> mc.player.onGround(), 20_000, 1500, Lot8Scenario::vie);
        serveur(s, "Combinaison de Fusion complète", "l8_fusion", 1500);
        faire(s, "La combinaison de Fusion", mc -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            mc.player.setYRot(15);
            mc.player.setXRot(5);
        }, 4000);
        faire(s, "De dos", mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK), 2000);
        // 100 blocs : de 60, les deux sauts (2 s d'écart exigés) laissaient le sol avant que le vol plané ne prenne
        serveur(s, "Lâché de 100 blocs", "l8_tres_haut", 200);
        saut(s, "Fusion : chute libre", false, 900);
        saut(s, "Saut propulsé en l'air", true, 200);
        saut(s, "Saut propulsé en l'air", false, 1900);
        saut(s, "Second saut propulsé", true, 200);
        saut(s, "Second saut propulsé", false, 600);
        saut(s, "Saut maintenu : vol plané", true, 5000);
        souple(s, "Vol plané jusqu'au sol, sans dégât", mc -> mc.options.keyJump.setDown(true),
                mc -> mc.player.onGround(), 40_000, 500, Lot8Scenario::vie);
        saut(s, "Posé", false, 1500);
        faire(s, "Vue à la première personne", mc -> mc.options.setCameraType(CameraType.FIRST_PERSON), 300);
    }

    // ---------------------------------------------------------------- fusée

    private static List<Button> boutons(Minecraft mc) {
        List<Button> out = new ArrayList<>();
        if (mc.screen instanceof PlanetsScreen screen) {
            for (String champ : new String[] {"buttons", "spaceStationButtons"}) {
                try {
                    var f = PlanetsScreen.class.getDeclaredField(champ);
                    f.setAccessible(true);
                    for (Object o : (List<?>) f.get(screen)) {
                        out.add((Button) o);
                    }
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }
            // les boutons de système solaire ne sont pas dans ces listes
            for (var enfant : screen.children()) {
                if (enfant instanceof Button b && b.visible && !out.contains(b)) {
                    out.add(b);
                }
            }
        }
        return out;
    }

    private static void presser(Minecraft mc, String texte, String exclu) {
        List<String> vus = new ArrayList<>();
        for (Button b : boutons(mc)) {
            String m = b.getMessage().getString();
            vus.add(m);
            if (m.toLowerCase(Locale.ROOT).contains(texte) && (exclu == null || !m.toLowerCase(Locale.ROOT).contains(exclu))) {
                LOG.info("[film] bouton pressé : {}", m);
                b.onPress();
                return;
            }
        }
        LOG.warn("[film] CONSTAT aucun bouton « {} » sur l'écran des planètes : {}", texte, vus);
    }

    private static String libelles(Minecraft mc) {
        StringBuilder t = new StringBuilder("boutons : ");
        for (Button b : boutons(mc)) {
            t.append(b.getMessage().getString()).append(" | ");
        }
        return t.toString();
    }

    private void fusee(List<FilmStep> s) {
        vue(s, "La fusée de rang 5", PAS.getX() + 0.5, -60, PAS.getZ() + 3.5, new Vec3(PAS.getX() + 0.5, -60,
                PAS.getZ() + 0.5), 800);
        serveur(s, "Pas de tir et fusée en main", "l8_pas_de_tir", 800);
        faire(s, "Le pas de tir posé", mc -> {
            select(mc, "ad_astra:launch_pad");
            placeOnTop(mc, PAS);
        }, 1500);
        faire(s, "La fusée de rang 5 posée dessus", mc -> {
            select(mc, S + "tier_5_rocket");
            useBlock(mc, PAS.above());
        }, 1500);
        faire(s, "La fusée de rang 5", mc -> tpLook(mc, PAS.getX() + 7, -60, PAS.getZ() + 10, 145, -12), 3500);
        serveur(s, "Cryo-carburant versé", "l8_carburant", 1000);
        souple(s, "Le joueur monte à bord", mc -> {
            tpLook(mc, PAS.getX() + 0.5, -60, PAS.getZ() + 2.8, 180, -30);
            mc.player.getInventory().selected = 8;
        }, mc -> {
            if (mc.player.getVehicle() != null) {
                return true;
            }
            if (mc.player.tickCount % 20 == 0) {
                for (var e : mc.level.entitiesForRendering()) {
                    if (FilmKit.id(e).equals(S + "tier_5_rocket")) {
                        regarder(mc, e.position().add(0, 1.5, 0));
                        mc.gameMode.interact(mc.player, e, InteractionHand.MAIN_HAND);
                    }
                }
            }
            return false;
        }, 10_000, 1500);
        faire(s, "Vue arrière", mc -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.player.setXRot(0);
        }, 1500);
        faire(s, "Espace : compte à rebours", mc -> mc.options.keyJump.setDown(true), 1200);
        faire(s, "Compte à rebours", mc -> mc.options.keyJump.setDown(false), 5000);
        souple(s, "Décollage, puis écran des planètes d'Ad Astra", mc -> {},
                mc -> mc.screen instanceof PlanetsScreen, 80_000, 3000, Lot8Scenario::vie);
        faire(s, "L'écran des planètes : le système Skyzer s'ajoute aux autres", mc -> {}, 3500);
        s.add(etape("Bouton « Skyzer System »", mc -> presser(mc, "système skyzer", null))
                .show(Lot8Scenario::libelles).hold(4000));
        s.add(etape("La Lune de Skyzer", mc -> presser(mc, "lune skyz", "orbit")).show(Lot8Scenario::libelles)
                .hold(4000));
        souple(s, "Atterrir", mc -> {
            if (mc.screen instanceof PlanetsScreen screen) {
                screen.land(SkyzerDimensions.SKYZER_MOON);
            }
        }, mc -> inDimension(mc, "skyzer_moon") && mc.screen == null, 30_000, 500);
        // le joueur arrive vers 600 blocs, l'atterrisseur pas encore monté : ne conclure qu'une fois au sol, sinon
        // l'atterrisseur laissé seul s'écrase et explose sur le joueur. La touche est rendue à chaque tick (un écran
        // qui se ferme la relâche).
        souple(s, "Descente en atterrisseur : espace maintenu pour freiner", mc -> {}, mc -> {
            // à -1,1 bloc/tick il faut ~60 blocs pour freiner, ensuite il descend à 1 bloc/s : freiner tard
            mc.options.keyJump.setDown(mc.player.getY() < 140);
            var v = mc.player.getVehicle();
            return mc.player.getY() < 250 && (v == null ? mc.player.onGround() : v.onGround());
        }, 85_000, 3000, Lot8Scenario::vie);
        faire(s, "Posé sur la Lune de Skyzer", mc -> mc.options.keyJump.setDown(false), 2000);
    }

    // ---------------------------------------------------------------- Lune

    private void lune(List<FilmStep> s) {
        faire(s, "Pied à terre", mc -> sneak(mc, true), 500);
        faire(s, "Pied à terre", mc -> sneak(mc, false), 500);
        serveur(s, "Sur la Lune", "l8_lune", 500);
        faire(s, "Vue à la première personne", mc -> mc.options.setCameraType(CameraType.FIRST_PERSON), 300);
        serveur(s, "Au sol", "l8_sol", 500);
        faire(s, "Le ciel, le sol lunaire, la jauge d'oxygène d'Ad Astra (somme des réservoirs)", mc -> {
            mc.player.setXRot(-15);
        }, 4000);
        for (int k = 0; k < 4; k++) {
            faire(s, "Le ciel de la Lune", mc -> {
                mc.player.setYRot(mc.player.getYRot() + 90);
                mc.player.setXRot(-25);
            }, 2200);
        }
        serveur(s, "Réservoirs vidés : le joueur étouffe", "l8_vide", 200);
        souple(s, "Réservoirs vidés : le joueur étouffe", mc -> mc.player.setXRot(0), mc -> mc.player.hurtTime > 0,
                12_000, 3000, Lot8Scenario::vie);
        serveur(s, "Réservoirs remplis : les dégâts cessent", "l8_plein", 200);
        s.add(etape("Réservoirs remplis : les dégâts cessent", mc -> {}).show(Lot8Scenario::vie).hold(4000));

        serveur(s, "La faune lunaire", "l8_faune", 1500);
        faire(s, "Brouteur de régolithe et Effleureur de cratère", mc -> mc.player.setXRot(15), 3500);
        for (String id : new String[] {"regolith_grazer", "crater_skimmer"}) {
            deprès(s, "De près : " + (id.equals("regolith_grazer") ? "Brouteur de régolithe" : "Effleureur de cratère"), id);
        }
        serveur(s, "La nuit : le Rôdeur ombral (le jour le dissout)", "l8_nuit", 500);
        serveur(s, "La nuit : le Rôdeur ombral (le jour le dissout)", "l8_rodeur", 2000);
        deprès(s, "Le Rôdeur ombral", "umbral_stalker");
        serveur(s, "Retour du jour", "l8_jour", 800);

        mode(s, "Caméra libre", "spectator");
        serveur(s, "Le relief de la Lune : cratères", "l8_relief", 300);
        chunks(s, "Le relief de la Lune : cratères", 4000);
        serveur(s, "Un avant-poste skyzéen né avec le terrain", "l8_avantposte", 300);
        chunks(s, "Un avant-poste skyzéen né avec le terrain", 3500);
        serveur(s, "L'avant-poste, de près", "l8_autre", 300);
        chunks(s, "L'avant-poste, de près", 3500);
        serveur(s, "Une épave de Messager", "l8_epave", 300);
        chunks(s, "Une épave de Messager", 3500);
        serveur(s, "L'épave, de près", "l8_autre", 300);
        chunks(s, "L'épave, de près", 3500);

        mode(s, "En survie", "survival");
        serveur(s, "Au sol", "l8_meteores", 1500);
        faire(s, "/skz event start meteor_shower", mc -> {
            mc.player.setXRot(-8);
            cmd(mc, "skz event start skyzer_beyond:meteor_shower");
        }, 1500);
        for (int k = 0; k < 4; k++) {
            faire(s, "Pluie de météores : annonce, puis impacts", mc -> {
                mc.player.setYRot(mc.player.getYRot() + (mc.player.tickCount % 2 == 0 ? 60 : 70));
                mc.player.setXRot(-12);
            }, 4500);
        }
        mode(s, "Caméra libre", "spectator");
        serveur(s, "Un cratère d'impact et sa Fusionite", "l8_cratere", 300);
        chunks(s, "Un cratère d'impact et sa Fusionite", 5000);
    }
}
