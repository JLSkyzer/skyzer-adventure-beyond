package fr.eriniumgroup.skyzer.dev;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.util.List;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;

/**
 * M0a — preuve en jeu, serveur dédié + client : racine /skz, bloc protégé (cassage normal impossible, démontage par
 * le propriétaire en accroupi + clic gauche, refus à un non-propriétaire, explosion sans effet).
 */
final class M0aScenario implements FilmScenario {

    private static final String ID = "skyzer_beyond:test_protected";
    private static final BlockPos SUPPORT = new BlockPos(0, -61, 3);
    private static final BlockPos T = new BlockPos(0, -60, 3);

    @Override
    public String id() {
        return "m0a";
    }

    private static String etat(Minecraft mc) {
        return "bloc=" + (blockIs(mc, T, ID) ? "test_protected" : mc.level.getBlockState(T).getBlock().getName().getString())
                + "  op=" + mc.player.hasPermissions(2) + "  sneak=" + mc.player.isShiftKeyDown();
    }

    @Override
    public List<FilmStep> steps() {
        return List.of(
                FilmStep.of("Le joueur Dev est connecté au serveur dédié (op, survie)",
                        mc -> { cmd(mc, "gamemode survival @s"); cmd(mc, "time set day"); })
                        .hold(2500).show(M0aScenario::etat),
                FilmStep.of("La racine /skz existe (« incomplete command » = reconnue)", mc -> cmd(mc, "skz"))
                        .hold(2500).show(M0aScenario::etat),
                FilmStep.of("Le staff se donne le bloc protégé d'essai", mc -> cmd(mc, "give @s " + ID))
                        .until(mc -> has(mc, ID)).hold(1500).show(M0aScenario::etat),
                FilmStep.of("Placement du joueur face au support", mc -> tpLook(mc, 0.5, -60, 0.5, 0f, 20.5f))
                        .until(mc -> mc.player.distanceToSqr(0.5, -60, 0.5) < 1.0).hold(1000).show(M0aScenario::etat),
                FilmStep.of("Pose du bloc : Dev en devient le propriétaire", mc -> placeOnTop(mc, SUPPORT))
                        .until(mc -> blockIs(mc, T, ID)).hold(2000).show(M0aScenario::etat),
                FilmStep.of("Casser normalement (clic gauche tenu) : impossible, dureté infinie", mc -> attack(mc, true))
                        .hold(4000).show(M0aScenario::etat),
                FilmStep.of("Le propriétaire s'accroupit", mc -> { attack(mc, false); sneak(mc, true); })
                        .hold(800).show(M0aScenario::etat),
                FilmStep.of("Accroupi + clic gauche : le propriétaire démonte son bloc", mc -> attack(mc, true))
                        .until(mc -> {
                            if (air(mc, T)) {
                                attack(mc, false); // sinon le clic maintenu casserait aussi l'herbe de support
                                return true;
                            }
                            return false;
                        }).hold(1500).show(M0aScenario::etat),
                FilmStep.of("Le bloc est rendu au propriétaire (ramassé)", mc -> {
                            attack(mc, false);
                            sneak(mc, false);
                            tpLook(mc, 0.5, -60, 3.5, 0f, 20.5f);
                        })
                        .until(mc -> has(mc, ID)).hold(1500).show(M0aScenario::etat),
                FilmStep.of("Repose du bloc : le joueur le sélectionne et se replace", mc -> { select(mc, ID); tpLook(mc, 0.5, -60, 0.5, 0f, 20.5f); })
                        .until(mc -> mc.player.distanceToSqr(0.5, -60, 0.5) < 1.0).hold(500).show(M0aScenario::etat),
                FilmStep.of("Le bloc est reposé", mc -> placeOnTop(mc, SUPPORT))
                        .until(mc -> blockIs(mc, T, ID)).hold(1500).show(M0aScenario::etat),
                FilmStep.of("Le bloc change de propriétaire (simule le bloc d'un autre joueur)",
                        mc -> cmd(mc, "data merge block 0 -60 3 {Owner:[I;1,2,3,4],OwnerName:\"AutreJoueur\"}"))
                        .hold(2000).show(M0aScenario::etat),
                FilmStep.of("Une TNT explose à côté du bloc protégé", mc -> cmd(mc, "summon tnt 2.5 -60 3.5 {Fuse:50}"))
                        .hold(5500).show(M0aScenario::etat),
                FilmStep.of("Dev perd ses droits de staff (deop)", mc -> cmd(mc, "deop " + mc.player.getGameProfile().getName()))
                        .until(mc -> !mc.player.hasPermissions(2)).hold(1500).show(M0aScenario::etat),
                FilmStep.of("Non-propriétaire, non-staff : accroupi", mc -> sneak(mc, true))
                        .hold(800).show(M0aScenario::etat),
                FilmStep.of("Clic gauche accroupi : refusé, le bloc reste", mc -> attack(mc, true))
                        .hold(4000).show(M0aScenario::etat),
                FilmStep.of("Fin : le bloc protégé est intact", mc -> { attack(mc, false); sneak(mc, false); })
                        .until(mc -> blockIs(mc, T, ID)).hold(2500).show(M0aScenario::etat));
    }
}
