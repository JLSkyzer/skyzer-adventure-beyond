package fr.eriniumgroup.skyzer.spawn.tavern;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

import java.util.List;

/** Source de rumeurs du Tableau : ruines, Gardiens, événements, lore. */
public interface RumorSource {

    String id();

    /** Vrai si {@link #rumors} peut répondre sans attendre ; sinon la source se prépare, et on redemande plus tard. */
    default boolean ready(ServerLevel spawnLevel, BlockPos boardPos) {
        return true;
    }

    /** Ce joueur connaît-il déjà ce lieu ({@link Rumor#place}) ? */
    default boolean known(ServerPlayer player, String place) {
        return false;
    }

    /** Du plus proche au plus lointain pour les rumeurs qui parlent d'un lieu. */
    List<Rumor> rumors(ServerLevel spawnLevel, BlockPos boardPos, RandomSource random);
}
