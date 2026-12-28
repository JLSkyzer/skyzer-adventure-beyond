package fr.eriniumgroup.skyzer.codex;

import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/** Recherche d'arène de la Boussole de résonance : implémentée par M15. */
public interface ResonanceLocator {

    /**
     * Arène la plus proche pour ce joueur et ce filtre ; thread serveur, au plus une fois par refroidissement. La réponse
     * peut venir plusieurs ticks plus tard.
     */
    void locate(ServerPlayer player, ItemStack compass, String filter, Consumer<Optional<GlobalPos>> then);

    /** Filtres proposés, dans l'ordre du cycle. */
    default List<String> filters() {
        return List.of("all");
    }
}
