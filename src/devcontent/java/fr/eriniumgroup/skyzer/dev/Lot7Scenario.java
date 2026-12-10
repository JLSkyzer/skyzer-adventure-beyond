package fr.eriniumgroup.skyzer.dev;

import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.world.entity.item.ItemEntity;
import fr.eriniumgroup.skyzer.world.mount.SkyGlider;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;
import static fr.eriniumgroup.skyzer.dev.FilmKit.*;

/**
 * M14 en jeu (faune, interactions, monstres, Planeur, Glaneur, trois mini-boss), puis le vrai monde : spawn, musique de
 * la taverne, Ruines M13/M15 générées dans le relief, créatures apparues seules. Monde normal, graine fixée. Le contenu
 * coupé par défaut est activé par {@code film.ps1} dans la config de ce film seulement.
 * Commande : {@code film.ps1 -Jalon lot7 -ArgsGradle '-PsansOptionnels'}.
 */
final class Lot7Scenario implements FilmScenario {

    private static final List<String> NOMS = List.of("Brouteur de Sève", "Scarabée d'airain", "Phalène astrale",
            "Planeur skyzéen", "Glaneur", "Spectre de rupture", "Rôdeur cristallin", "Mite d'engrenage");
    private static final String S = "skyzer_beyond:";

    private Vec3 depart = Vec3.ZERO;
    private long dernierEssai;

    @Override
    public String id() {
        return "lot7";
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
        serveur(s, "Monde normal ; faune, Ruines, géodes et Gardiens activés pour ce seul film", "l7_monde", 800);
        taverne(s);
        faune(s);
        planeur(s);
        glaneur(s);
        miniboss(s);
        ruines(s);
        sauvages(s);
        return s;
    }

    private static void taverne(List<FilmStep> s) {
        mode(s, "Caméra libre", "spectator");
        serveur(s, "Le spawn, posé par le mod dans le vrai relief", "l7_spawn", 300);
        chunks(s, "Le spawn, posé par le mod dans le vrai relief", 3500);
        serveur(s, "Le spawn, de l'autre côté", "l7_spawnh", 300);
        chunks(s, "Le spawn, de l'autre côté", 3500);
        mode(s, "En survie", "survival");
        serveur(s, "Dans la Taverne des Éveillés", "l7_taverne", 1000);
        souple(s, "La musique de la taverne démarre", mc -> {}, mc -> !FilmSounds.flux.isEmpty(), 15_000, 4000,
                mc -> "demandée : " + FilmSounds.demandee + "   flux : " + FilmSounds.flux);
        for (int k = 1; k <= 3; k++) {
            int tour = k;
            faire(s, "La salle de la taverne", mc -> {
                mc.player.setYRot(mc.player.getYRot() + 90);
                mc.player.setXRot(8);
            }, tour == 3 ? 3000 : 2500);
        }
    }

    private static void faune(List<FilmStep> s) {
        mode(s, "Caméra libre", "spectator");
        BlockPos p = Lot7Plan.PORTRAITS;
        vue(s, "Vers la scène de la faune", p.getX() + 17.5, p.getY() + 6, p.getZ() + 18,
                new Vec3(p.getX() + 17.5, p.getY(), p.getZ()), 500);
        serveur(s, "Plateau posé en l'air pour voir la faune sur fond de ciel", "l7_scene", 500);
        serveur(s, "Les huit créatures de M14", "l7_portraits", 500);
        chunks(s, "Les huit créatures de M14", 3500);
        for (int i = 0; i < Lot7Plan.CREATURES.size(); i++) {
            double x = p.getX() + 5 * i + 0.5, z = p.getZ() + 0.5;
            boolean grand = Lot7Plan.CREATURES.get(i).equals("sky_glider")
                    || Lot7Plan.CREATURES.get(i).equals("rupture_wraith");
            double d = grand ? 3.6 : 2.2;
            vue(s, NOMS.get(i), x + d * 0.65, p.getY() + (grand ? 0.6 : 0), z + d,
                    new Vec3(x, p.getY() + (grand ? 1.0 : 0.6), z), 2600);
            vue(s, NOMS.get(i) + " (profil)", x + d, p.getY() + (grand ? 0.6 : 0), z - 0.2,
                    new Vec3(x, p.getY() + (grand ? 1.0 : 0.6), z), 1600);
        }
        serveur(s, "Scène rangée", "l7_nettoyer", 200);

        BlockPos a = Lot7Plan.ATELIER;
        mode(s, "En survie", "survival");
        vue(s, "Les gestes de récolte", a.getX() + 0.5, a.getY(), a.getZ() + 4, new Vec3(a.getX() + 0.5,
                a.getY() + 0.8, a.getZ() + 0.5), 500);
        serveur(s, "Un Brouteur, une Phalène, un Scarabée ; cisailles et fiole en poche", "l7_atelier", 2500);
        souple(s, "Cisailles sur le Brouteur : il donne de la mousse de Sève", mc -> {
            select(mc, "minecraft:shears");
        }, mc -> {
            LivingEntity e = proche(mc, S + "sap_grazer");
            if (e == null) {
                return false;
            }
            if (mc.player.distanceTo(e) > 3.2) {
                tpLook(mc, e.getX() + 0.6, e.getY(), e.getZ() + 2.2, 180, 20);
                return false;
            }
            if (compte(mc, S + "seve_moss") > 0) {
                return true;
            }
            if (!ramasser(mc, S + "seve_moss")) {
                utiliser(mc, S + "sap_grazer");
            }
            return false;
        }, 15_000, 2500, mc -> "mousse de Sève : " + compte(mc, S + "seve_moss"));
        souple(s, "Fiole sur la Phalène : poussière astrale", mc -> {
            select(mc, "minecraft:glass_bottle");
            LivingEntity e = proche(mc, S + "star_moth");
            if (e != null) {
                tpLook(mc, e.getX(), Lot7Plan.SOL + 1, e.getZ() + 2.2, 180, 0);
            }
        }, mc -> {
            if (mc.player.tickCount % 20 == 0 && compte(mc, S + "astral_dust") == 0) {
                utiliser(mc, S + "star_moth");
            }
            return compte(mc, S + "astral_dust") > 0;
        }, 8000, 2500, mc -> "poussière astrale : " + compte(mc, S + "astral_dust"));
        souple(s, "Le Scarabée d'airain mue (délai raccourci pour le film) : la chitine se ramasse", mc -> {
            LivingEntity e = proche(mc, S + "brass_beetle");
            if (e != null) {
                tpLook(mc, e.getX() - 0.4, e.getY(), e.getZ() + 2.4, 180, 35);
            }
        }, mc -> {
            ramasser(mc, S + "brass_chitin"); // la chitine tombe sous le Scarabée
            return compte(mc, S + "brass_chitin") > 0;
        }, 20_000, 2500,
                mc -> "chitine d'airain en poche : " + compte(mc, S + "brass_chitin"));
        serveur(s, "Scène rangée", "l7_nettoyer", 200);

        BlockPos c = Lot7Plan.ENCLOS;
        mode(s, "Caméra libre", "spectator");
        vue(s, "En liberté", c.getX() + 0.5, c.getY() + 5, c.getZ() + 10, Vec3.atCenterOf(c), 500);
        serveur(s, "En liberté : marche et vol (animations)", "l7_enclos", 7000);
        vue(s, "En liberté : de près", c.getX() - 4, c.getY() + 1, c.getZ() + 4.5, Vec3.atCenterOf(c), 5000);
        serveur(s, "Scène rangée", "l7_nettoyer", 200);

        monstre(s, "rupture_wraith", "Le Spectre de rupture attaque");
        monstre(s, "crystal_prowler", "Le Rôdeur cristallin attaque");
        monstre(s, "cog_mite", "La Mite d'engrenage attaque");
    }

    /** Une pile de cet objet est au sol : après l'avoir laissée voir, le joueur va la chercher. */
    private static boolean ramasser(Minecraft mc, String objet) {
        for (var e : mc.level.entitiesForRendering()) {
            if (e instanceof ItemEntity i && ForgeRegistries.ITEMS.getKey(i.getItem().getItem()).toString().equals(objet)) {
                if (i.tickCount > 40 && mc.player.distanceToSqr(i) > 0.5 && mc.player.tickCount % 20 == 0) {
                    tpLook(mc, i.getX(), i.getY(), i.getZ(), 180, 45);
                }
                return true;
            }
        }
        return false;
    }

    private static void monstre(List<FilmStep> s, String id, String legende) {
        BlockPos g = Lot7Plan.GLANAGE;
        mode(s, "En survie", "survival");
        vue(s, legende, g.getX() + 0.5, g.getY(), g.getZ() + 3, new Vec3(g.getX() + 0.5, g.getY() + 0.8,
                g.getZ() - 4), 300);
        faire(s, legende, mc -> cmd(mc, String.format(Locale.ROOT,
                "summon skyzer_beyond:%s %d %d %d {PersistenceRequired:1b}", id, g.getX(), g.getY(), g.getZ() - 5)), 400);
        souple(s, legende, mc -> {}, mc -> {
            LivingEntity e = proche(mc, S + id);
            if (e != null) {
                regarder(mc, e.getBoundingBox().getCenter());
            }
            return mc.player.hurtTime > 0;
        }, 9000, 1200, mc -> vie(mc, S + id));
        serveur(s, "Scène rangée", "l7_nettoyer", 200);
    }

    // ---------------------------------------------------------------- Planeur

    private static SkyGlider planeurClient(Minecraft mc) {
        return proche(mc, S + "sky_glider") instanceof SkyGlider g ? g : null;
    }

    private String vol(Minecraft mc) {
        SkyGlider g = planeurClient(mc);
        if (g == null) {
            return "";
        }
        double d = Math.hypot(g.getX() - depart.x, g.getZ() - depart.z);
        return String.format(Locale.ROOT, "distance %.0f blocs   altitude %.0f   battements %d%s", d, g.getY(), g.flaps(),
                mc.player.getVehicle() == g ? "" : "   (pied à terre)");
    }

    private void battre(List<FilmStep> s, String legende) {
        s.add(etape(legende, mc -> mc.options.keyJump.setDown(true)).show(this::vol).hold(700));
        s.add(etape(legende, mc -> mc.options.keyJump.setDown(false)).show(this::vol).hold(1700));
    }

    private void planeur(List<FilmStep> s) {
        BlockPos e = Lot7Plan.ENVOL;
        mode(s, "En survie", "survival");
        vue(s, "Le Planeur skyzéen, au bord du plateau", e.getX() + 2.6, e.getY(), e.getZ() + 1.5,
                new Vec3(e.getX() + 0.5, e.getY() + 1, e.getZ() + 0.5), 300);
        serveur(s, "Friandises de Sève et harnais en poche", "l7_planeur", 1500);
        souple(s, "Friandise de Sève jusqu'à l'apprivoiser (25 % par bouchée)", mc -> select(mc, S + "sap_treat"), mc -> {
            SkyGlider g = planeurClient(mc);
            if (g == null) {
                return false;
            }
            if (g.isTame()) {
                return true;
            }
            if (System.currentTimeMillis() - dernierEssai > 700) {
                dernierEssai = System.currentTimeMillis();
                utiliser(mc, S + "sky_glider");
            }
            return false;
        }, 40_000, 2000, mc -> "friandises restantes : " + compte(mc, S + "sap_treat"));
        souple(s, "Le harnais", mc -> select(mc, S + "glider_harness"), mc -> {
            SkyGlider g = planeurClient(mc);
            if (g == null) {
                return false;
            }
            if (g.isSaddled()) {
                return true;
            }
            if (main(mc, S + "glider_harness") && System.currentTimeMillis() - dernierEssai > 800) {
                dernierEssai = System.currentTimeMillis();
                utiliser(mc, S + "sky_glider");
            }
            return false;
        }, 8000, 1500);
        souple(s, "En selle (main vide)", mc -> mc.player.getInventory().selected = 8, mc -> {
            if (mc.player.getVehicle() instanceof SkyGlider) {
                return true;
            }
            if (mc.player.getMainHandItem().isEmpty() && System.currentTimeMillis() - dernierEssai > 800) {
                dernierEssai = System.currentTimeMillis();
                utiliser(mc, S + "sky_glider");
            }
            return false;
        }, 8000, 1000, this::vol);
        faire(s, "Vue de derrière, face au vide à l'ouest", mc -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.player.setYRot(90);
            mc.player.setXRot(10);
            depart = mc.player.position();
        }, 2000);
        battre(s, "Premier battement (saut maintenu puis lâché) : il décolle");
        s.add(etape("Il plane au-delà du bord", mc -> mc.player.setXRot(8)).show(this::vol).hold(6000));
        for (int k = 2; k <= 5; k++) {
            battre(s, "Battement " + k + " sur 5");
        }
        s.add(etape("Sixième appui : plus de battement, il continue de descendre", mc -> mc.options.keyJump.setDown(true))
                .show(this::vol).hold(700));
        s.add(etape("Sixième appui : plus de battement, il continue de descendre", mc -> mc.options.keyJump.setDown(false))
                .show(this::vol).hold(2500));
        s.add(etape("Virage au regard", mc -> mc.player.setYRot(180)).show(this::vol).hold(5000));
        souple(s, "Regard vers le bas : il plonge, puis se pose", mc -> mc.player.setXRot(45), mc -> {
            if (mc.player.getVehicle() instanceof SkyGlider g && (g.onGround() || g.isInWater())) {
                mc.player.setXRot(10);
                return true;
            }
            return !(mc.player.getVehicle() instanceof SkyGlider);
        }, 45_000, 3000, this::vol);
        faire(s, "Pied à terre", mc -> sneak(mc, true), 600);
        s.add(etape("Pied à terre", mc -> sneak(mc, false)).show(this::vol).hold(2500));
    }

    // ---------------------------------------------------------------- Glaneur

    private void glaneur(List<FilmStep> s) {
        BlockPos g = Lot7Plan.GLANAGE;
        mode(s, "En survie", "survival");
        vue(s, "Retour au plateau : le Glaneur", g.getX() + 0.5, g.getY(), g.getZ() + 3,
                new Vec3(g.getX() + 0.5, g.getY() + 1, g.getZ()), 500);
        faire(s, "Vue à la première personne", mc -> mc.options.setCameraType(CameraType.FIRST_PERSON), 500);
        serveur(s, "Un Glaneur sauvage ; noyau d'éveil en main", "l7_glaneur", 1500);
        souple(s, "Le noyau d'éveil l'apprivoise", mc -> select(mc, S + "awakening_core"), mc -> {
            LivingEntity e = proche(mc, S + "gleaner");
            if (e instanceof TamableAnimal t && t.isTame()) {
                return true;
            }
            if (e != null && System.currentTimeMillis() - dernierEssai > 800) {
                dernierEssai = System.currentTimeMillis();
                if (mc.player.distanceTo(e) > 3.5) {
                    tpLook(mc, e.getX(), g.getY(), e.getZ() + 2.5, 180, 0);
                } else {
                    utiliser(mc, S + "gleaner");
                }
            }
            return false;
        }, 12_000, 2000);
        faire(s, "Le butin est lâché au sol, le joueur reste à distance", mc -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            // à moins de 6 blocs (rayon de glanage) de tous les objets, sans les ramasser soi-même
            tpLook(mc, g.getX() + 0.5, g.getY(), g.getZ() + 3.5, 180, 24);
        }, 300);
        serveur(s, "Le butin est lâché au sol, le joueur reste à distance", "l7_lacher", 200);
        souple(s, "Le Glaneur ramasse pour son maître", mc -> {}, mc -> compte(mc, "minecraft:diamond") >= 3
                        && compte(mc, "minecraft:iron_ingot") >= 8, 25_000, 2500,
                mc -> "diamants " + compte(mc, "minecraft:diamond") + "  or " + compte(mc, "minecraft:gold_ingot")
                        + "  fer " + compte(mc, "minecraft:iron_ingot") + "  pommes " + compte(mc, "minecraft:apple"));
        faire(s, "L'inventaire après ramassage", mc -> mc.setScreen(new InventoryScreen(mc.player)), 2500);
        faire(s, "Échap", mc -> keyOnScreen(mc, 256), 400);
        serveur(s, "Scène rangée", "l7_nettoyer", 200);
    }

    // ---------------------------------------------------------------- mini-boss

    private static void miniboss(List<FilmStep> s) {
        BlockPos a = Lot7Plan.ARENE;
        serveur(s, "Une lame de film pour les mini-boss", "l6_epee", 200);
        String[][] boss = {{"rupture_bramble", "Ronce de rupture"}, {"rogue_automaton", "Automate dévoyé"},
                {"rupture_herald", "Héraut de la rupture"}};
        for (String[] b : boss) {
            String id = S + b[0];
            mode(s, "En survie", "survival");
            vue(s, "Mini-boss : " + b[1], a.getX() + 0.5, a.getY(), a.getZ() + 6, new Vec3(a.getX() + 0.5,
                    a.getY() + 2, a.getZ() - 4), 300);
            faire(s, "/skz miniboss spawn " + b[0], mc -> cmd(mc, "execute positioned " + a.getX() + " " + a.getY() + " "
                    + (a.getZ() - 4) + " run skz miniboss spawn " + b[0]), 800);
            souple(s, b[1] + " : son annonce, sa barre de vie, son attaque", mc -> select(mc, "minecraft:netherite_sword"),
                    mc -> {
                        LivingEntity e = proche(mc, id);
                        if (e != null) {
                            regarder(mc, e.getBoundingBox().getCenter());
                        }
                        return mc.player.hurtTime > 0;
                    }, 12_000, 1500, mc -> vie(mc, id));
            var combat = frapper(id, a.getY());
            souple(s, "Riposte à la Lame du film", mc -> {}, combat, 60_000, 1500, mc -> vie(mc, id));
            faire(s, "Le butin du participant", mc -> mc.setScreen(new InventoryScreen(mc.player)), 3000);
            faire(s, "Échap", mc -> keyOnScreen(mc, 256), 400);
            serveur(s, "Scène rangée", "l7_nettoyer", 200);
        }
    }

    // ---------------------------------------------------------------- vrai monde

    private static void ruines(List<FilmStep> s) {
        mode(s, "Caméra libre", "spectator");
        faire(s, "M13 et M15 : les Ruines générées avec le monde (recherche comme /locate)",
                mc -> mc.player.getAbilities().setFlyingSpeed(0), 800);
        for (int i = 0; i < Lot7Plan.RUINES.size(); i++) {
            String nom = "En vrai relief : " + Lot7Plan.NOMS_RUINES.get(i);
            serveur(s, nom, "l7_ruine" + i, 300);
            chunks(s, nom, 3000);
            serveur(s, nom + " (de près)", "l7_ruine_autre" + i, 300);
            chunks(s, nom + " (de près)", 2500);
        }
        serveur(s, "Une géode de Sève née avec le terrain (coupée en deux pour le film)", "l7_geode", 300);
        chunks(s, "Une géode de Sève née avec le terrain (coupée en deux pour le film)", 5000);
    }

    private static void sauvages(List<FilmStep> s) {
        for (int i = 0; i < 3; i++) {
            serveur(s, "Créatures apparues seules avec le terrain", "l7_sauvage" + i, 300);
            chunks(s, "Créatures apparues seules avec le terrain", 3000);
        }
    }
}
