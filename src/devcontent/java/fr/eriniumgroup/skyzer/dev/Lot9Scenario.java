package fr.eriniumgroup.skyzer.dev;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.eriniumgroup.skyzer.space.city.block.LightBridgeAnchorBlock;
import fr.eriniumgroup.skyzer.space.city.layout.CityAnchors;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;
import static fr.eriniumgroup.skyzer.dev.FilmKit.*;

/**
 * M17 en jeu : la Cité Figée (îles, ciel, quartiers), un pont rallumé et traversé, les deux énigmes, les vagues de
 * l'Atelier, la Gardienne des Jardins, l'Écho de la Rupture et son sanctuaire, la Tempête, la Résonance, les
 * créatures et la chute dans le vide. {@code space.enabled} et {@code city.enabled} ne sont mis que dans la config de
 * ce film. Commande : {@code film.ps1 -Jalon lot9 -ArgsGradle '-PsansOptionnels'}.
 */
final class Lot9Scenario implements FilmScenario {

    private static final Logger LOG = LogManager.getLogger("skyzer-film");
    private static final String S = "skyzer_beyond:";
    private static final String DONE = "key:skyzer_beyond.city.quarter.done";
    private static final int TOP = CityAnchors.TOP_Y;

    private BlockPos trouve = BlockPos.ZERO;
    private long dernierEssai;

    @Override
    public String id() {
        return "lot9";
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
        mode(s, "Caméra libre", "spectator");
        serveur(s, "M17 : espace et Cité activés pour ce seul film ; combinaison de Fusion équipée", "l9_monde", 500);
        s.add(etape("Arrivée dans la Cité Figée", mc -> FilmRunner.couper(true))
                .until(mc -> inDimension(mc, "frozen_city")).hold(0));
        chunks(s, "Arrivée dans la Cité Figée", 500);
        tour(s);
        pont(s);
        serveur(s, "Une lame de film pour les défis", "l6_epee", 200);
        enigme(s, "market", "l9_marche", "Le Marché : son phare pose une énigme");
        vagues(s);
        enigme(s, "observatory", "l9_observatoire", "L'Observatoire : une constellation à recomposer");
        jardins(s);
        palais(s);
        evenements(s);
        creatures(s);
        vide(s);
        return s;
    }

    private static void plan(List<FilmStep> s, String legende, String etape, int holdMs) {
        planCharge(s, legende, etape, holdMs);
    }

    private static void tour(List<FilmStep> s) {
        plan(s, "La Cité Figée : le Palais, au centre, et ses ponts éteints vers les quatre quartiers", "l9_vue_ensemble", 5000);
        plan(s, "La Cité de l'autre côté", "l9_vue_envers", 4000);
        faire(s, "Le ciel : anneaux et aurores", mc -> {
            mc.player.setXRot(-35);
            mc.player.setYRot(0);
        }, 3000);
        for (int k = 0; k < 3; k++) {
            faire(s, "Le ciel de la Cité", mc -> mc.player.setYRot(mc.player.getYRot() + 100), 2500);
        }
        plan(s, "Le Palais", "l9_vue_palais", 4000);
        plan(s, "Le quartier du Marché", "l9_vue_marche", 4000);
        plan(s, "Le quartier de l'Atelier", "l9_vue_atelier", 4000);
        plan(s, "Le quartier de l'Observatoire", "l9_vue_observatoire", 4000);
        plan(s, "Le quartier des Jardins", "l9_vue_jardins", 4000);
        plan(s, "Loin du centre : les îles de givre", "l9_vue_givre", 4000);
    }

    // ---------------------------------------------------------------- blocs

    /** Premier bloc de ce type autour de {@code c} (côté client). */
    private boolean chercher(Minecraft mc, String blockId, int cx, int cz, int rayon) {
        var cible = block(blockId);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        double best = Double.MAX_VALUE;
        for (int x = cx - rayon; x <= cx + rayon; x++) {
            for (int z = cz - rayon; z <= cz + rayon; z++) {
                for (int y = TOP - 4; y <= TOP + 40; y++) {
                    if (mc.level.getBlockState(p.set(x, y, z)).is(cible)) {
                        double d = Math.hypot(x - cx, z - cz) + Math.abs(y - TOP);
                        if (d < best) {
                            best = d;
                            trouve = p.immutable();
                        }
                    }
                }
            }
        }
        return best < Double.MAX_VALUE;
    }

    private static boolean libre(Minecraft mc, BlockPos p) {
        return mc.level.getBlockState(p).getCollisionShape(mc.level, p).isEmpty()
                && mc.level.getBlockState(p.above()).getCollisionShape(mc.level, p.above()).isEmpty()
                && !mc.level.getBlockState(p.below()).getCollisionShape(mc.level, p.below()).isEmpty();
    }

    /** Se place à deux ou trois blocs du bloc trouvé, tourné vers lui. */
    private void approcher(Minecraft mc) {
        for (int r = 2; r <= 4; r++) {
            for (int[] d : new int[][] {{0, 1}, {1, 0}, {0, -1}, {-1, 0}}) {
                for (int dy = -2; dy <= 1; dy++) {
                    BlockPos p = trouve.offset(d[0] * r, dy, d[1] * r);
                    if (libre(mc, p)) {
                        Vec3 c = Vec3.atCenterOf(trouve);
                        double dx = c.x - (p.getX() + 0.5), dz = c.z - (p.getZ() + 0.5);
                        tpLook(mc, p.getX() + 0.5, p.getY(), p.getZ() + 0.5, lacet(dx, dz),
                                tangage(dx, c.y - p.getY() - 1.62, dz));
                        return;
                    }
                }
            }
        }
        LOG.warn("[film] CONSTAT aucune place libre près de {}", trouve);
        tpLook(mc, trouve.getX() + 0.5, trouve.getY() + 1, trouve.getZ() + 2.5, 180, 30);
    }

    private void rejoindre(List<FilmStep> s, String legende, String blockId, CityAnchors a) {
        chunks(s, legende, 1500);
        souple(s, legende, mc -> {}, mc -> chercher(mc, blockId, a.x(), a.z(), a.radius()), 15_000, 300,
                mc -> blockId + " : " + trouve.toShortString());
        mode(s, "En survie", "survival");
        faire(s, legende, this::approcher, 2500);
    }

    // ---------------------------------------------------------------- pont

    private void pont(List<FilmStep> s) {
        // téléporter avant de repasser en survie : le plan précédent est loin, au-dessus du vide
        faire(s, "Au bout du Palais, côté Marché", mc -> tpLook(mc, 0.5, TOP + 1, -58.5, 180, 10), 300);
        mode(s, "En survie", "survival");
        faire(s, "Au bout du Palais, côté Marché", mc -> {}, 2200);
        serveur(s, "Fusionite raffinée en main", "l9_pont", 500);
        // dès maintenant : une raie peut aussi pousser le joueur devant la borne, avant le clic
        serveur(s, "Fusionite raffinée en main", "l9_appuis", 200);
        souple(s, "La borne d'ancrage du pont, éteint", mc -> mc.player.getInventory().selected = 0,
                mc -> chercher(mc, S + "light_bridge_anchor", 0, -64, 5), 15_000, 300, mc -> trouve.toShortString());
        faire(s, "La borne d'ancrage du pont, éteint", mc -> {
            tpLook(mc, trouve.getX() + 0.5, trouve.getY() + 1, trouve.getZ() + 2.8, 180, 30);
        }, 3000);
        souple(s, "Clic droit avec la Fusionite : le pont de lumière s'allume", mc -> dernierEssai = 0, mc -> {
            if (mc.level.getBlockState(trouve).getOptionalValue(LightBridgeAnchorBlock.LIT).orElse(false)) {
                return true;
            }
            // un clic perdu (joueur déplacé, hors de portée) est refait : sans pont, la traversée tombe dans le vide
            if (System.currentTimeMillis() - dernierEssai > 1500) {
                dernierEssai = System.currentTimeMillis();
                // jamais téléportation et clic ensemble : le serveur ignore le clic tant que le déplacement n'est pas confirmé
                if (mc.player.distanceToSqr(trouve.getX() + 0.5, trouve.getY() + 1, trouve.getZ() + 2.8) > 1) {
                    tpLook(mc, trouve.getX() + 0.5, trouve.getY() + 1, trouve.getZ() + 2.8, 180, 30);
                } else {
                    useBlock(mc, trouve);
                }
            }
            return false;
        }, 12_000, 3500);
        faire(s, "Le pont allumé", mc -> {
            mc.player.setXRot(8);
            mc.player.setYRot(180);
        }, 2500);
        faire(s, "Traversée à pied", mc -> {
            tpLook(mc, 0.5, trouve.getY() + 1, trouve.getZ() - 0.5, 180, 12);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }, 800);
        // cap recorrigé à chaque tick : un écart de quelques degrés sort le joueur du pont (large de 3 blocs)
        souple(s, "Traversée à pied", mc -> {}, mc -> {
            mc.player.setYRot(lacet(0.5 - mc.player.getX(), -6));
            mc.options.keyUp.setDown(true);
            mc.options.keySprint.setDown(true);
            return mc.player.getZ() < -130;
        }, 25_000, 300, mc -> String.format(Locale.ROOT, "x %.1f  y %.1f  z %.1f",
                mc.player.getX(), mc.player.getY(), mc.player.getZ()));
        faire(s, "Au-dessus du vide", mc -> {
            mc.options.keyUp.setDown(false);
            mc.options.keySprint.setDown(false);
        }, 1500);
        faire(s, "Au-dessus du vide", mc -> mc.player.setYRot(90), 2000);
        faire(s, "Vue à la première personne", mc -> mc.options.setCameraType(CameraType.FIRST_PERSON), 300);
        mode(s, "Caméra libre", "spectator");
        serveur(s, "Caméra libre", "l9_appuis_fin", 100);
        plan(s, "Le pont de lumière vu de côté", "l9_vue_pont", 4000);
        plan(s, "Le pont de lumière depuis le Palais", "l9_vue_pont2", 3500);
    }

    // ---------------------------------------------------------------- énigmes

    private static JsonObject etatPage(Minecraft mc) {
        JsonElement e = pageState(mc);
        return e instanceof JsonObject o ? o : new JsonObject();
    }

    /** Remplit la page comme un joueur qui connaît la réponse (lue dans le fichier du serveur de ce film). */
    private static void repondre(Minecraft mc) {
        try {
            JsonObject etat = etatPage(mc);
            String question = etat.has("question") ? etat.get("question").getAsString() : "";
            JsonObject root = JsonParser.parseString(Files.readString(
                    Path.of("..", "run-server", "config", "skyzer_beyond", "city", "riddles.json"))).getAsJsonObject();
            for (JsonElement r : root.getAsJsonArray("riddles")) {
                JsonObject o = r.getAsJsonObject();
                boolean match = o.getAsJsonObject("question").entrySet().stream()
                        .anyMatch(q -> q.getValue().getAsString().equals(question));
                if (!match) {
                    continue;
                }
                if (o.has("sequence") && o.getAsJsonArray("sequence").size() > 0) {
                    JsonArray seq = o.getAsJsonArray("sequence");
                    StringBuilder js = new StringBuilder("(function(){var b=document.querySelectorAll('#stars button');");
                    for (int i = 0; i < seq.size(); i++) {
                        js.append("setTimeout(function(){b[").append(seq.get(i).getAsInt()).append("].click();},")
                                .append(500 * (i + 1)).append(");");
                    }
                    js.append("setTimeout(function(){document.getElementById('send').click();},")
                            .append(500 * (seq.size() + 3)).append(");})()");
                    page(mc, js.toString());
                } else {
                    String answer = o.getAsJsonArray("answers").get(0).getAsString();
                    page(mc, "(function(){document.getElementById('answer').value=" + new Gson().toJson(answer)
                            + ";setTimeout(function(){document.getElementById('send').click();},2200);})()");
                }
                return;
            }
            LOG.warn("[film] CONSTAT question introuvable dans riddles.json : {}", question);
        } catch (IOException | RuntimeException e) {
            LOG.warn("[film] CONSTAT réponse impossible : {}", e.toString());
        }
    }

    private void enigme(List<FilmStep> s, String quartier, String etape, String titre) {
        CityAnchors a = CityAnchors.valueOf(quartier.toUpperCase(Locale.ROOT));
        mode(s, "Caméra libre", "spectator");
        serveur(s, titre, etape, 300);
        rejoindre(s, titre, S + "quarter_beacon", a);
        souple(s, "Clic droit sur le phare : l'énigme", mc -> {
            FilmAcks.expect(DONE);
            mc.player.getInventory().selected = 8;
            useBlock(mc, trouve);
        }, mc -> webScreenIs(mc, "city_riddle") && painted(mc), 15_000, 4000);
        souple(s, "La réponse", Lot9Scenario::repondre, mc -> FilmAcks.received(DONE), 15_000, 3000);
        faire(s, "Quartier réussi : lanternes rallumées et récompense", mc -> {
            if (mc.screen != null) {
                keyOnScreen(mc, 256);
            }
        }, 3500);
    }

    // ---------------------------------------------------------------- combats

    private void combat(List<FilmStep> s, String legende, String entite, int maxMs) {
        var frappe = frapper(entite, TOP - 2);
        souple(s, legende, mc -> {
            select(mc, "minecraft:netherite_sword");
        }, mc -> {
            frappe.test(mc);
            return FilmAcks.received(DONE);
        }, maxMs, 3000, mc -> vie(mc, entite));
    }

    private void vagues(List<FilmStep> s) {
        mode(s, "Caméra libre", "spectator");
        serveur(s, "L'Atelier : trois vagues de Sentinelles d'élite", "l9_atelier", 300);
        rejoindre(s, "L'Atelier : trois vagues de Sentinelles d'élite", S + "quarter_beacon", CityAnchors.WORKSHOP);
        faire(s, "Clic droit sur le phare : première vague", mc -> {
            FilmAcks.expect(DONE);
            mc.player.getInventory().selected = 8;
            useBlock(mc, trouve);
        }, 5000);
        combat(s, "Les vagues", S + "elite_sentinel", 80_000);
    }

    private void jardins(List<FilmStep> s) {
        mode(s, "Caméra libre", "spectator");
        serveur(s, "Les Jardins : la Gardienne de givre", "l9_jardins", 300);
        rejoindre(s, "Les Jardins : la Gardienne de givre", S + "quarter_beacon", CityAnchors.GARDENS);
        faire(s, "Clic droit sur le phare : la Gardienne s'éveille", mc -> {
            FilmAcks.expect(DONE);
            mc.player.getInventory().selected = 8;
            useBlock(mc, trouve);
        }, 800);
        souple(s, "La Gardienne et son attaque", mc -> {}, mc -> {
            LivingEntity e = proche(mc, S + "frost_warden");
            if (e != null) {
                regarder(mc, e.getBoundingBox().getCenter());
            }
            return false;
        }, 5000, 300, mc -> vie(mc, S + "frost_warden"));
        combat(s, "Combat contre la Gardienne", S + "frost_warden", 80_000);
    }

    private void palais(List<FilmStep> s) {
        mode(s, "Caméra libre", "spectator");
        serveur(s, "Le Palais : l'autel de la Rupture", "l9_palais", 300);
        rejoindre(s, "Le Palais : l'autel de la Rupture", S + "rupture_altar", CityAnchors.PALACE);
        faire(s, "Les quatre quartiers faits, l'autel répond : l'Écho de la Rupture", mc -> {
            mc.player.getInventory().selected = 8;
            useBlock(mc, trouve);
        }, 800);
        souple(s, "L'Écho de la Rupture, ses attaques", mc -> {}, mc -> {
            LivingEntity e = proche(mc, S + "echo_of_rupture");
            if (e != null) {
                regarder(mc, e.getBoundingBox().getCenter());
            }
            return false;
        }, 8000, 300, mc -> vie(mc, S + "echo_of_rupture"));
        var frappe = frapper(S + "echo_of_rupture", TOP - 2);
        souple(s, "Combat contre l'Écho", mc -> select(mc, "minecraft:netherite_sword"), frappe, 100_000, 4000,
                mc -> vie(mc, S + "echo_of_rupture"));
        mode(s, "Caméra libre", "spectator");
        chunks(s, "Le sanctuaire scellé", 500);
        souple(s, "Le sanctuaire scellé", mc -> {}, mc -> chercher(mc, S + "sanctum_door", 0, 0, 64), 10_000, 300);
        mode(s, "En survie", "survival");
        faire(s, "La porte du sanctuaire", mc -> {
            tpLook(mc, trouve.getX() + 0.5, trouve.getY(), trouve.getZ() + 3.5, 180, 0);
        }, 3000);
        faire(s, "Le vainqueur de l'Écho la traverse", mc -> useBlock(mc, trouve), 4000);
        faire(s, "Dans le sanctuaire", mc -> mc.player.setYRot(mc.player.getYRot() + 120), 3000);
        faire(s, "Dans le sanctuaire", mc -> mc.player.setYRot(mc.player.getYRot() + 120), 3000);
    }

    // ---------------------------------------------------------------- événements, créatures, vide

    private static void evenements(List<FilmStep> s) {
        faire(s, "Retour devant le Palais", mc -> tpLook(mc, 0.5, TOP + 1, 52.5, 180, -5), 2000);
        faire(s, "/skz event start frost_storm", mc -> cmd(mc, "skz event start skyzer_beyond:frost_storm"), 2000);
        faire(s, "Tempête de givre : l'annonce", mc -> {}, 5000);
        faire(s, "Tempête de givre : le brouillard et les Échos", mc -> {}, 6000);
        for (int k = 0; k < 3; k++) {
            faire(s, "Tempête de givre", mc -> mc.player.setYRot(mc.player.getYRot() + 90), 3000);
        }
        faire(s, "La tempête se dissipe", mc -> mc.player.setXRot(-5), 10_000);
        serveur(s, "Échos de tempête retirés", "l9_nettoyer", 200);
        faire(s, "/skz event start resonance", mc -> cmd(mc, "skz event start skyzer_beyond:resonance"), 3000);
        faire(s, "Résonance : un quartier s'illumine, son défi vaut un bonus", mc -> mc.player.setXRot(-15), 4000);
        for (int k = 0; k < 4; k++) {
            faire(s, "Résonance", mc -> mc.player.setYRot(mc.player.getYRot() + 90), 2000);
        }
    }

    private static void creatures(List<FilmStep> s) {
        faire(s, "Les créatures de la Cité", mc -> tpLook(mc, 0.5, TOP + 1, 56.5, 0, 8), 1500);
        serveur(s, "Brouteur de cristal, Écho, Raie du vide, Sentinelle d'élite, Gardienne", "l9_mobs", 4000);
        for (String id : new String[] {"crystal_grazer", "echo", "void_ray", "elite_sentinel", "frost_warden"}) {
            // la caméra reste du côté du Palais : de côté, elle sortait de l'île et le joueur tombait
            souple(s, "De près : " + id.replace('_', ' '), mc -> {
                LivingEntity e = proche(mc, S + id);
                if (e != null) {
                    tpLook(mc, e.getX(), TOP + 1, e.getZ() - e.getBbHeight() - 2.2, 0, 0);
                    regarder(mc, e.getBoundingBox().getCenter());
                } else {
                    LOG.warn("[film] CONSTAT créature absente : {}", id);
                }
            }, mc -> {
                LivingEntity e = proche(mc, S + id);
                if (e != null) {
                    regarder(mc, e.getBoundingBox().getCenter());
                }
                return false;
            }, 2500, 600);
        }
        serveur(s, "Scène rangée", "l9_nettoyer", 200);
    }

    private static void vide(List<FilmStep> s) {
        serveur(s, "La chute dans le vide", "l9_vide", 200);
        souple(s, "La chute dans le vide", mc -> {}, mc -> mc.screen instanceof DeathScreen, 25_000, 3000,
                mc -> String.format(Locale.ROOT, "altitude %.0f", mc.player.getY()));
        s.set(s.size() - 1, s.get(s.size() - 1).mortel()); // la seule mort voulue de tous les films
        faire(s, "Réapparition", mc -> mc.player.respawn(), 6000);
        s.set(s.size() - 1, s.get(s.size() - 1).mortel());
    }
}
