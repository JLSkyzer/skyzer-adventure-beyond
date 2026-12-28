package fr.eriniumgroup.skyzer.protection.guard;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;

/** Bloc où un clic gauche peut servir à autre chose qu'à casser : il a alors ses propres droits, le Domaine ne s'en mêle pas. */
public interface HandPicked {

    /** Vrai si ce clic gauche prend quelque chose au lieu de casser. */
    boolean picks(Player p, BlockPos pos);
}
