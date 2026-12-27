package fr.eriniumgroup.skyzer.warehouse.craft;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Une fabrication demandée. Elle vit dans {@code warehouse.dat}, dans le même fichier que les soutes : le seul compteur,
 * {@link #made}, avance quand un robot prend le résultat au poste, donc en même temps que le registre.
 */
public final class Order {

    public final UUID id, player;
    public final String playerName;
    /** Un bloc de l'Entrepôt qui l'a reçue : il dit à quel réseau elle appartient. */
    public final UUID store;
    public final Card<ItemKey> card;
    public final long runs;
    /** Résultats déjà pris par un robot. */
    public long made;
    public boolean paused, cancelled;
    /** Pas gardé : relu à chaque passage. */
    public Cause cause = Cause.NONE;
    public Cause told = Cause.NONE;

    public Order(UUID id, UUID player, String playerName, UUID store, Card<ItemKey> card, long runs) {
        this.id = id;
        this.player = player;
        this.playerName = playerName;
        this.store = store;
        this.card = card;
        this.runs = runs;
    }

    /** La même commande, tenue par un autre bloc du même Entrepôt. */
    public Order at(UUID other) {
        Order o = new Order(id, player, playerName, other, card, runs);
        o.made = made;
        o.paused = paused;
        o.cancelled = cancelled;
        o.cause = cause;
        o.told = told;
        return o;
    }

    /** Résultats par tour. */
    public long each() {
        return card.gives().get(card.result().key());
    }

    public long wanted() {
        return runs * each();
    }

    public boolean done() {
        return made >= wanted();
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", id);
        t.putUUID("Player", player);
        t.putString("Name", playerName);
        t.putUUID("Store", store);
        t.put("Card", Cards.save(card));
        t.putLong("Runs", runs);
        t.putLong("Made", made);
        t.putBoolean("Paused", paused);
        t.putBoolean("Cancelled", cancelled);
        return t;
    }

    /** {@code null} si un objet de la carte n'existe plus : rien n'est perdu, ce qui est en route sera rangé. */
    @Nullable
    public static Order load(CompoundTag t) {
        Card<ItemKey> c = Cards.load(t.getCompound("Card"));
        if (c == null) {
            return null;
        }
        Order o = new Order(t.getUUID("Id"), t.getUUID("Player"), t.getString("Name"), t.getUUID("Store"), c, t.getLong("Runs"));
        o.made = t.getLong("Made");
        o.paused = t.getBoolean("Paused");
        o.cancelled = t.getBoolean("Cancelled");
        return o;
    }
}
