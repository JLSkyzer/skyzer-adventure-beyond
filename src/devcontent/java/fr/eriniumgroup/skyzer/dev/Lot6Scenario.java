package fr.eriniumgroup.skyzer.dev;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.codex.ResonanceCompassItem;
import fr.eriniumgroup.skyzer.fusion.FusionCoreBlock;
import fr.eriniumgroup.skyzer.world.ruin.SapDoorBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;
import top.theillusivec4.curios.common.network.NetworkHandler;
import top.theillusivec4.curios.common.network.client.CPacketOpenCurios;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;

/**
 * M13 et M15 en jeu : Sève et Fusionite, porte à Sève, Sentinelles, géode, Ruines des trois familles posées depuis leur
 * .schem, les trois Gardiens (éveil, combat, butin), Boussole de résonance, Fusion et reliques. Le contenu coupé par
 * défaut est activé par {@code film.ps1} dans la config du serveur de ce film seulement. Le décor vient de
 * {@link Lot6Server} ({@code /skzfilm l6_*}).
 * Commande : {@code film.ps1 -Jalon lot6 -ArgsGradle '-PsansOptionnels'}.
 */
final class Lot6Scenario implements FilmScenario {

    private static final String K = "skyzer_beyond.";
    private static final List<String> NOMS = List.of("de la Sève", "de l'Engrenage", "des Étoiles");
    private static final List<String> GARDIENS = List.of("Vélarbre", "Forgeaxe", "Astréon");
    private static final List<String> COEURS = List.of("seve_heart", "gear_heart", "stellar_heart");

    private long dernierCoup;
    private long dernierSaut;

    @Override
    public String id() {
        return "lot6";
    }

    @Override
    public boolean login() {
        return true;
    }

    @Override
    public boolean titre() {
        return true;
    }

    // ---------------------------------------------------------------- briques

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
        }).until(mc -> mc.screen == null).hold(400));
    }

    /** Regarde {@code cible} depuis les pieds {@code (x, y, z)}. */
    private static void vue(List<FilmStep> s, String legende, double x, double y, double z, Vec3 cible, int holdMs) {
        double dx = cible.x - x, dy = cible.y - y - 1.62, dz = cible.z - z;
        float yaw = (float) (Mth.atan2(dz, dx) * 180 / Math.PI) - 90;
        float pitch = (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180 / Math.PI);
        s.add(etape(legende, mc -> tpLook(mc, x, y, z, yaw, pitch)).hold(holdMs));
    }

    private static void mode(List<FilmStep> s, String legende, boolean spectateur) {
        s.add(etape(legende, mc -> cmd(mc, "gamemode " + (spectateur ? "spectator" : "survival")))
                .until(mc -> mc.player.isSpectator() == spectateur).hold(200));
    }

    private static Vec3 centre(BlockPos pos) {
        return Vec3.atCenterOf(pos);
    }

    private static boolean message(String key) {
        return FilmAcks.received("key:" + K + key);
    }

    private static void oublier(String key) {
        FilmAcks.expect("key:" + K + key);
    }

    private static String etat(Minecraft mc, String path) {
        JsonElement e = pageState(mc);
        if (!(e instanceof JsonObject o) || !o.has(path)) {
            return "";
        }
        JsonElement v = o.get(path);
        return v.isJsonPrimitive() ? v.getAsString() : v.toString();
    }

    private static boolean pageFusion(Minecraft mc, String key, String value) {
        return webScreenIs(mc, "fusion") && painted(mc) && etat(mc, key).equals(value);
    }

    private static String etatFusion(Minecraft mc) {
        return etat(mc, "status") + " " + etat(mc, "progress") + "/" + etat(mc, "time");
    }

    @Override
    public List<FilmStep> steps() {
        List<FilmStep> s = new ArrayList<>();
        entree(s);
        materiaux(s);
        porte(s);
        sentinelles(s);
        geode(s);
        serveur(s, "Une lame de film pour les Gardiens", "l6_epee", 200);
        for (int f = 0; f < Lot6Plan.FAMILLES.size(); f++) {
            famille(s, f);
        }
        boussole(s);
        fusion(s);
        reliques(s);
        return s;
    }

    private static void entree(List<FilmStep> s) {
        // le libellé « Connexion au monde » est celui que film.ps1 reconnaît pour refaire un passage
        s.add(etape("Connexion au monde", FilmActions::connect)
                .until(mc -> mc.level != null && mc.player != null).hold(4000));
        s.add(etape("Accueil du staff : fermé", mc -> {
            if (mc.screen != null) {
                keyOnScreen(mc, 256);
            }
        }).until(mc -> mc.screen == null).hold(500));
        serveur(s, "Poches vidées", "calme", 200);
        serveur(s, "M13 et M15 : contenu activé pour ce seul film (Dev protégé et voyant dans le noir)", "l6_monde", 1500);
    }

    // ---------------------------------------------------------------- M13

    private static void materiaux(List<FilmStep> s) {
        BlockPos m = Lot6Plan.MATERIAUX;
        vue(s, "M13 : vers l'atelier de la Sève et de la Fusionite", m.getX(), -60, m.getZ() - 5,
                centre(m.above()), 800);
        serveur(s, "Devant : bourgeons et cristaux de Sève. Derrière : minerai et blocs de Fusionite", "l6_materiaux", 3500);
        vue(s, "En cadres : cristal de Sève, Fusionite brute, Fusionite raffinée", m.getX() - 0.5, -60,
                m.getZ() - 3.2, new Vec3(m.getX() - 0.5, -59.5, m.getZ() - 1), 4000);
    }

    private static void porte(List<FilmStep> s) {
        BlockPos d = Lot6Plan.PORTE;
        vue(s, "La porte à Sève", d.getX() + 1.5, -60, d.getZ() - 3.5, new Vec3(d.getX() + 1, -59, d.getZ()), 500);
        serveur(s, "Fermée : le socle attend un cristal de Sève", "l6_porte", 2500);
        s.add(etape("Le cristal dans le socle : la porte s'ouvre", mc -> {
            select(mc, "skyzer_beyond:sap_crystal");
            useBlock(mc, Lot6Plan.SOCLE);
        }).until(mc -> mc.level.getBlockState(Lot6Plan.PORTE).getOptionalValue(SapDoorBlock.OPEN).orElse(false))
                .hold(3500));
    }

    private static void sentinelles(List<FilmStep> s) {
        BlockPos p = Lot6Plan.SENTINELLES;
        double x = p.getX() + 0.5, z = p.getZ() + 0.5;
        vue(s, "Les quatre Sentinelles", x, -60, z - 12, new Vec3(x, -58, z), 500);
        serveur(s, "Les quatre Sentinelles, neutres tant qu'on ne pille pas", "l6_sentinelles", 3500);
        vue(s, "Le Gardien de pierre (warden)", x - 7, -60, z - 4.5, new Vec3(x - 7, -58.8, z), 2800);
        vue(s, "La Lanceuse de Sève", x - 3, -60, z - 4.5, new Vec3(x - 3, -59, z), 2800);
        vue(s, "Le Drone", x + 1, -60, z - 3.5, new Vec3(x + 1, -58.7, z), 2800);
        vue(s, "Le Colosse", x + 7, -60, z - 8, new Vec3(x + 7, -57.5, z), 3200);
    }

    private static void geode(List<FilmStep> s) {
        Vec3 c = centre(Lot6Plan.GEODE.offset(5, 5, 5));
        mode(s, "Caméra libre", true);
        vue(s, "Une géode de Sève (posée en l'air pour la voir)", c.x - 4, c.y + 3, c.z - 13, c, 500);
        serveur(s, "Géode de Sève : basalte, calcite, cristaux de Sève", "l6_geode", 2800);
        vue(s, "À l'intérieur de la géode", c.x, c.y - 1.62, c.z, c.add(3, -1, 1), 2500);
        vue(s, "À l'intérieur de la géode", c.x, c.y - 1.62, c.z, c.add(-2, -2, -3), 2500);
    }

    // ---------------------------------------------------------------- Ruines et Gardiens

    private void famille(List<FilmStep> s, int f) {
        String nom = NOMS.get(f);
        BlockPos petite = Lot6Plan.petite(f), moyenne = Lot6Plan.moyenne(f), grand = Lot6Plan.complexe(f);
        mode(s, "Caméra libre", true);
        double mx = (petite.getX() + moyenne.getX()) / 2.0;
        vue(s, "Les Ruines " + nom, mx, -45, petite.getZ() - 30, new Vec3(mx, -59, petite.getZ()), 500);
        serveur(s, "Petite et moyenne Ruines " + nom + ", posées depuis leur .schem", "l6_ruines" + f, 2800);
        vue(s, "La petite Ruine " + nom, petite.getX() + 9, -53, petite.getZ() - 11, centre(petite.above(2)), 2200);
        vue(s, "Dans la moyenne Ruine " + nom, moyenne.getX() + 0.5, -59.6, moyenne.getZ() + 6.5,
                centre(moyenne.offset(0, 2, -4)), 2800);
        vue(s, "Le grand complexe " + nom, grand.getX() + 28, -30, grand.getZ() + 44, centre(grand.above(2)), 500);
        serveur(s, "Grand complexe " + nom + " : arène, cœur d'arène, Sentinelles", "l6_complexe" + f, 3000);
        // dans l'enceinte mais en spectateur : le Gardien ne s'éveille pas encore
        vue(s, "L'intérieur du complexe " + nom, grand.getX() + 13.5, -55, grand.getZ() + 14.5,
                centre(grand.above(2)), 2500);
        gardien(s, f);
    }

    private static Entity trouver(Minecraft mc, int f) {
        String id = "skyzer_beyond:guardian_" + Lot6Plan.FAMILLES.get(f);
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof LivingEntity l && l.isAlive()
                    && ForgeRegistries.ENTITY_TYPES.getKey(e.getType()).toString().equals(id)) {
                return e;
            }
        }
        return null;
    }

    /** Tourne la vue vers le Gardien (comme à la souris) ; renvoie sa vie pour le bandeau. */
    private static String viser(Minecraft mc, int f) {
        if (!(trouver(mc, f) instanceof LivingEntity g)) {
            return "";
        }
        Vec3 d = g.position().add(0, g.getBbHeight() * 0.6, 0).subtract(mc.player.getEyePosition());
        float yaw = (float) (Mth.atan2(d.z, d.x) * 180 / Math.PI) - 90;
        mc.player.setYRot(mc.player.getYRot() + Mth.wrapDegrees(yaw - mc.player.getYRot()));
        mc.player.setXRot((float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180 / Math.PI));
        return "vie " + Math.round(g.getHealth()) + " / " + Math.round(g.getMaxHealth());
    }

    /** Un coup toutes les 700 ms ; hors de portée (Gardien volant), le joueur se replace à côté de lui. */
    private boolean frapper(Minecraft mc, int f, BlockPos coeur) {
        Entity g = trouver(mc, f);
        if (g == null) {
            return true;
        }
        long now = System.currentTimeMillis();
        // la portée du jeu se mesure de l'œil à la boîte de la cible (3 blocs) : au-delà, le serveur ignore le coup
        if (g.getBoundingBox().distanceToSqr(mc.player.getEyePosition()) > 2.5 * 2.5) {
            if (now - dernierSaut >= 500) {
                dernierSaut = now;
                Vec3 vers = centre(coeur).subtract(g.position()).multiply(1, 0, 1);
                Vec3 cote = vers.lengthSqr() < 1 ? new Vec3(0, 0, 1) : vers.normalize();
                Vec3 at = g.position().add(cote.scale(g.getBbWidth() / 2 + 1.5));
                tpLook(mc, at.x, Math.max(-60, g.getY()), at.z, mc.player.getYRot(), mc.player.getXRot());
            }
        } else if (now - dernierCoup >= 700) {
            dernierCoup = now;
            mc.gameMode.attack(mc.player, g);
            mc.player.swing(InteractionHand.MAIN_HAND);
        }
        return false;
    }

    private void gardien(List<FilmStep> s, int f) {
        BlockPos coeur = Lot6Plan.complexe(f);
        String nom = GARDIENS.get(f);
        s.add(etape("Dans l'arène", mc -> {
            tpLook(mc, coeur.getX() + 0.5, -60, coeur.getZ() + 10.5, 180, f == 2 ? -15 : 0);
            select(mc, "minecraft:netherite_sword");
        }).hold(300));
        s.add(etape("En survie dans l'arène : " + nom + " s'éveille", mc -> cmd(mc, "gamemode survival"))
                .show(mc -> viser(mc, f))
                .until(mc -> !mc.player.isSpectator() && trouver(mc, f) != null).hold(2500));
        s.add(etape(nom + " attaque (Dev est protégé par le film)", mc -> {})
                .show(mc -> viser(mc, f)).hold(5000));
        s.add(etape("Riposte à la Lame du film", mc -> select(mc, "minecraft:netherite_sword"))
                .show(mc -> viser(mc, f)).until(mc -> frapper(mc, f, coeur)).hold(2000));
        s.add(etape("Butin : le Cœur " + NOMS.get(f), mc -> {})
                .until(mc -> has(mc, "skyzer_beyond:" + COEURS.get(f))).hold(700));
        s.add(etape("Le butin dans l'inventaire", mc -> mc.setScreen(new InventoryScreen(mc.player))).hold(2800));
        fermer(s);
    }

    // ---------------------------------------------------------------- Boussole

    private static void boussole(List<FilmStep> s) {
        mode(s, "Caméra au sol", true);
        s.add(etape("La Boussole de résonance", mc -> tpLook(mc, 1300.5, -60, 1495.5, 180, 12)).hold(600));
        mode(s, "En survie", false);
        serveur(s, "Monde plat sans structures : le film désigne à la Boussole les arènes posées", "l6_compas", 500);
        s.add(etape("Boussole en main", mc -> select(mc, "skyzer_beyond:resonance_compass"))
                .until(mc -> mc.player.getMainHandItem().is(item("skyzer_beyond:resonance_compass"))).hold(1200));
        s.add(etape("L'arène la plus proche : distance arrondie, aiguille vers elle", mc -> {
            oublier("codex.compass.found");
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        }).until(mc -> message("codex.compass.found")
                && ResonanceCompassItem.target(mc.player.getMainHandItem()) != null).hold(4000));
        s.add(etape("Accroupi...", mc -> sneak(mc, true)).hold(1200));
        s.add(etape("Accroupi + clic : filtre sur la Sève", mc -> {
            oublier("codex.compass.filter");
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        }).until(mc -> message("codex.compass.filter")).hold(1200));
        // le délai de la Boussole (5 s) est passé pendant les deux étapes précédentes
        s.add(etape("Debout", mc -> sneak(mc, false)).hold(1200));
        s.add(etape("La Boussole désigne le complexe de la Sève", mc -> {
            oublier("codex.compass.found");
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        }).until(mc -> message("codex.compass.found")
                && ResonanceCompassItem.target(mc.player.getMainHandItem()) != null).hold(3500));
    }

    // ---------------------------------------------------------------- Fusion

    private static void fusion(List<FilmStep> s) {
        BlockPos n = Lot6Plan.NOYAU;
        Vec3 cube = centre(n.south());
        BlockPos devant = n.north(3);
        vue(s, "M15 : la Fusion", n.getX() + 4.5, -60, n.getZ() - 4.5, cube, 600);
        serveur(s, "Le cube de Fusion, il manque le port de mana", "l6_fusion", 2800);
        vue(s, "Devant le noyau", n.getX() + 0.5, -60, devant.getZ() + 0.5, centre(n), 300);
        s.add(etape("Noyau : structure incomplète, le port manquant est nommé", mc -> {
            mc.player.getInventory().selected = 8;
            useBlock(mc, n);
        }).until(mc -> pageFusion(mc, "formed", "false")).show(Lot6Scenario::etatFusion).hold(3500));
        fermer(s);
        serveur(s, "Pose du port de mana", "l6_mana", 200);
        vue(s, "La structure de Fusion", n.getX() + 4.5, -60, n.getZ() - 4.5, cube, 200);
        attendre(s, "La structure est formée : le noyau s'allume",
                mc -> mc.level.getBlockState(n).getOptionalValue(FusionCoreBlock.FORMED).orElse(false), 3000);
        vue(s, "Devant le noyau", n.getX() + 0.5, -60, devant.getZ() + 0.5, centre(n), 300);
        serveur(s, "Fusionite raffinée, manasteel, laiton", "l6_ingredients", 200);
        s.add(etape("L'écran du Noyau, structure formée", mc -> {
            mc.player.getInventory().selected = 8;
            useBlock(mc, n);
        }).until(mc -> pageFusion(mc, "formed", "true")).show(Lot6Scenario::etatFusion).hold(2000));
        s.add(etape("Ingrédients déposés : il manque rotation, mana et énergie", mc -> {
            quickMove(mc, "skyzer_beyond:refined_fusionite");
            quickMove(mc, "botania:manasteel_ingot");
            quickMove(mc, "create:brass_ingot");
        }).until(mc -> mc.player.containerMenu.slots.get(2).hasItem()).show(Lot6Scenario::etatFusion).hold(3000));
        s.add(etape("Moteur à 64 tours/minute, ports remplis par le film : la fusion tourne", mc -> {
            FilmAcks.expect("l6_alimenter");
            cmd(mc, "skzfilm l6_alimenter");
        }).until(mc -> FilmAcks.received("l6_alimenter") && etat(mc, "status").equals("running"))
                .show(Lot6Scenario::etatFusion).hold(2000));
        s.add(etape("La fusion aboutit : un lingot d'alliage de Fusion", mc -> {})
                .until(mc -> mc.player.containerMenu.slots.get(9).getItem()
                        .is(item("skyzer_beyond:fusion_alloy_ingot")))
                .show(Lot6Scenario::etatFusion).hold(3500));
        s.add(etape("L'alliage récupéré", mc -> mc.gameMode.handleInventoryMouseClick(
                mc.player.containerMenu.containerId, 9, 0, ClickType.QUICK_MOVE, mc.player)).hold(1500));
        fermer(s);
    }

    // ---------------------------------------------------------------- reliques

    private static void reliques(List<FilmStep> s) {
        BlockPos r = Lot6Plan.RELIQUES;
        Vec3 mur = new Vec3(r.getX(), -58.2, r.getZ());
        vue(s, "Les reliques", r.getX() + 0.5, -60, r.getZ() - 4.2, mur, 400);
        serveur(s, "Les onze reliques", "l6_reliques", 4000);
        serveur(s, "Nuit, sans vision", "l6_nuit", 2500);
        serveur(s, "Lentille de Sève, Anneau de Fusion, Talisman équipés : on voit, et l'armure monte", "l6_porter", 200);
        attendre(s, "Lentille de Sève : vision nocturne ; Anneau de Fusion : armure",
                mc -> mc.player.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION)
                        && mc.player.getArmorValue() > 0, 3500);
        s.add(etape("Les trois emplacements de reliques (Curios)", mc -> NetworkHandler.INSTANCE.send(
                PacketDistributor.SERVER.noArg(), new CPacketOpenCurios(ItemStack.EMPTY)))
                .until(mc -> mc.screen != null && mc.screen.getClass().getSimpleName().contains("Curios")).hold(4000));
        fermer(s);
    }
}
