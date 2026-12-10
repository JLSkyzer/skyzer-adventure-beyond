package fr.eriniumgroup.skyzer.codex;

import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/** Recherche d'arène de la Boussole de résonance : implémentée par M15. */
public interface ResonanceLocator {

    /** Arène la plus proche pour ce joueur et ce filtre ; thread serveur, au plus une fois par refroidissement. */
    Optional<GlobalPos> locate(ServerPlayer player, ItemStack compass, String filter);

    /** Filtres proposés, dans l'ordre du cycle. */
    default List<String> filters() {
        return List.of("all");
    }
}
