package fr.eriniumgroup.skyzer.dev;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;

/**
 * Briques communes des films lot7 à lot9. Les attentes sont « souples » : une condition jamais remplie ne bloque pas le
 * film, elle écrit une ligne {@code [film] CONSTAT} au journal client, que l'on relit après la prise.
 */
final class FilmKit {

    private static final Logger LOG = LogManager.getLogger("skyzer-film");

    private FilmKit() {}

    static FilmStep etape(String legende, Consumer<Minecraft> action) {
        return FilmStep.of(legende, action).hold(300);
    }

    static void faire(List<FilmStep> s, String legende, Consumer<Minecraft> action, int holdMs) {
        s.add(etape(legende, action).hold(holdMs));
    }

    /** Étape préparée par le serveur : attend son accusé. */
    static void serveur(List<FilmStep> s, String legende, String etape, int holdMs) {
        s.add(etape(legende, mc -> {
            FilmAcks.expect(etape);
            cmd(mc, "skzfilm " + etape);
        }).until(mc -> FilmAcks.received(etape)).hold(holdMs));
    }

    /** Attend {@code condition} au plus {@code maxMs} ; au-delà, constat au journal et le film continue. */
    static void souple(List<FilmStep> s, String legende, Consumer<Minecraft> action, Predicate<Minecraft> condition,
                       int maxMs, int holdMs, Function<Minecraft, String> valeurs) {
        long[] debut = new long[1];
        s.add(FilmStep.of(legende, mc -> {
            debut[0] = System.currentTimeMillis();
            action.accept(mc);
        }).show(valeurs).until(mc -> {
            if (condition.test(mc)) {
                LOG.info("[film] vérifié : {} | {}", legende, valeurs.apply(mc));
                return true;
            }
            if (System.currentTimeMillis() - debut[0] > maxMs) {
                LOG.warn("[film] CONSTAT non obtenu : {} | {}", legende, valeurs.apply(mc));
                return true;
            }
            return false;
        }).hold(holdMs));
    }

    static void souple(List<FilmStep> s, String legende, Consumer<Minecraft> action, Predicate<Minecraft> condition,
                       int maxMs, int holdMs) {
        souple(s, legende, action, condition, maxMs, holdMs, mc -> "");
    }

    static void mode(List<FilmStep> s, String legende, String mode) {
        s.add(etape(legende, mc -> cmd(mc, "gamemode " + mode))
                .until(mc -> mc.gameMode.getPlayerMode().getName().equals(mode)).hold(200));
    }

    static float lacet(double dx, double dz) {
        return (float) (Mth.atan2(dz, dx) * 180 / Math.PI) - 90;
    }

    static float tangage(double dx, double dy, double dz) {
        return (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180 / Math.PI);
    }

    /** Regarde {@code cible} depuis les pieds {@code (x, y, z)}. */
    static void vue(List<FilmStep> s, String legende, double x, double y, double z, Vec3 cible, int holdMs) {
        double dx = cible.x - x, dy = cible.y - y - 1.62, dz = cible.z - z;
        faire(s, legende, mc -> tpLook(mc, x, y, z, lacet(dx, dz), tangage(dx, dy, dz)), holdMs);
    }

    /** Tourne la vue (comme à la souris) vers un point. */
    static void regarder(Minecraft mc, Vec3 cible) {
        Vec3 d = cible.subtract(mc.player.getEyePosition());
        mc.player.setYRot(mc.player.getYRot() + Mth.wrapDegrees(lacet(d.x, d.z) - mc.player.getYRot()));
        mc.player.setXRot(tangage(d.x, d.y, d.z));
    }

    /** Vue plus rapide à charger : attend que les chunks visibles soient dessinés (25 s au plus). */
    static void chunks(List<FilmStep> s, String legende, int holdMs) {
        // hasRenderedAllChunks est vrai tant que rien n'est arrivé : attendre aussi que le nombre de chunks reçus
        // ne bouge plus.
        long[] debut = new long[1];
        long[] stable = new long[2];
        s.add(etape(legende, mc -> {
            debut[0] = System.currentTimeMillis();
            stable[0] = -1;
        }).until(mc -> {
            long now = System.currentTimeMillis();
            int n = mc.level.getChunkSource().getLoadedChunksCount();
            if (n != stable[0]) {
                stable[0] = n;
                stable[1] = now;
            }
            boolean ici = mc.level.getChunkSource().hasChunk(mc.player.getBlockX() >> 4, mc.player.getBlockZ() >> 4);
            boolean pret = now - debut[0] > 25_000 || now - debut[0] > 3000 && now - stable[1] > 2000 && ici
                    && mc.levelRenderer.hasRenderedAllChunks();
            if (pret) {
                FilmRunner.couper(false);
            }
            return pret;
        }).hold(holdMs));
    }

    /** Plan fixe posé par le serveur : rien n'est filmé entre le saut de la caméra et le terrain dessiné. */
    static void planCharge(List<FilmStep> s, String legende, String etape, int holdMs) {
        s.add(etape(legende, mc -> FilmRunner.couper(true)).hold(0));
        serveur(s, legende, etape, 300);
        chunks(s, legende, holdMs);
    }

    static String id(Entity e) {
        return ForgeRegistries.ENTITY_TYPES.getKey(e.getType()).toString();
    }

    /** L'entité vivante de ce type la plus proche du joueur, côté client. */
    static LivingEntity proche(Minecraft mc, String id) {
        LivingEntity best = null;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof LivingEntity l && l.isAlive() && id(e).equals(id)
                    && (best == null || l.distanceToSqr(mc.player) < best.distanceToSqr(mc.player))) {
                best = l;
            }
        }
        return best;
    }

    /** Clic droit sur l'entité la plus proche de ce type, la vue tournée vers elle. */
    static boolean utiliser(Minecraft mc, String id) {
        LivingEntity e = proche(mc, id);
        if (e == null) {
            return false;
        }
        regarder(mc, e.getBoundingBox().getCenter());
        mc.gameMode.interact(mc.player, e, InteractionHand.MAIN_HAND);
        mc.player.swing(InteractionHand.MAIN_HAND);
        return true;
    }

    static boolean main(Minecraft mc, String itemId) {
        return mc.player.getMainHandItem().is(item(itemId));
    }

    static int compte(Minecraft mc, String itemId) {
        int n = 0;
        for (var st : mc.player.getInventory().items) {
            if (st.is(item(itemId))) {
                n += st.getCount();
            }
        }
        return n;
    }

    /**
     * Combat à l'épée : un coup toutes les 700 ms ; hors de portée, le joueur se replace à côté de la cible, jamais sous
     * {@code sol}. Vrai quand la cible n'existe plus.
     */
    static Predicate<Minecraft> frapper(String id, double sol) {
        long[] dernier = new long[2];
        boolean[] vu = new boolean[1];
        return mc -> {
            LivingEntity g = proche(mc, id);
            if (g == null) {
                return vu[0];
            }
            vu[0] = true;
            long now = System.currentTimeMillis();
            regarder(mc, g.position().add(0, g.getBbHeight() * 0.6, 0));
            if (g.getBoundingBox().distanceToSqr(mc.player.getEyePosition()) > 2.5 * 2.5) {
                if (now - dernier[0] >= 500) {
                    dernier[0] = now;
                    Vec3 d = mc.player.position().subtract(g.position()).multiply(1, 0, 1);
                    Vec3 cote = d.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : d.normalize();
                    Vec3 at = g.position().add(cote.scale(g.getBbWidth() / 2 + 1.5));
                    tpLook(mc, at.x, Math.max(sol, g.getY()), at.z, mc.player.getYRot(), mc.player.getXRot());
                }
            } else if (now - dernier[1] >= 700) {
                dernier[1] = now;
                mc.gameMode.attack(mc.player, g);
                mc.player.swing(InteractionHand.MAIN_HAND);
            }
            return false;
        };
    }

    static String vie(Minecraft mc, String id) {
        LivingEntity g = proche(mc, id);
        return g == null ? "" : "vie " + Math.round(g.getHealth()) + " / " + Math.round(g.getMaxHealth());
    }
}
