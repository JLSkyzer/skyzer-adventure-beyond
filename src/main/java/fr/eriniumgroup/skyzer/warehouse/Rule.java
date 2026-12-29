package fr.eriniumgroup.skyzer.warehouse;

import net.minecraft.nbt.CompoundTag;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Ce qu'un joueur a réglé pour un objet dans son Entrepôt (S8.4, S8.5) : une quantité à toujours garder, ou l'interdiction de le
 * prendre pour fabriquer ; et le favori qu'on relance d'un clic (S7.1).
 *
 * @param store un bloc de l'Entrepôt : il dit à quel réseau appartient la règle
 * @param min   0 : pas de minimum
 * @param again combien en refaire d'un clic ; 0 : pas un favori
 * @param batch combien en refaire au moins quand le stock passe sous {@code min} ; 0 : juste ce qui manque
 */
public record Rule(UUID store, UUID player, String playerName, ItemKey key, long min, boolean banned, long again, long batch) {

    /** Elle ne dit plus rien : autant l'oublier. */
    boolean empty() {
        return min <= 0 && !banned && again <= 0;
    }

    Rule at(UUID other) {
        return new Rule(other, player, playerName, key, min, banned, again, batch);
    }

    public CompoundTag save() {
        CompoundTag t = key.save(min);
        t.putUUID("Store", store);
        t.putUUID("Player", player);
        t.putString("Name", playerName);
        t.putBoolean("Banned", banned);
        t.putLong("Again", again);
        t.putLong("Batch", batch);
        return t;
    }

    @Nullable
    public static Rule load(CompoundTag t) {
        ItemKey k = ItemKey.load(t);
        return k == null ? null : new Rule(t.getUUID("Store"), t.getUUID("Player"), t.getString("Name"), k, t.getLong("Count"), t.getBoolean("Banned"), t.getLong("Again"), t.getLong("Batch"));
    }
}
