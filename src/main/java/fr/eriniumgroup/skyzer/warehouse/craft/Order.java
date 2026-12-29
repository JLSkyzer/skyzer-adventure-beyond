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
    /** Commande qui attend ce que celle-ci fabrique : une étape va dans les racks, et personne n'en est prévenu. */
    @Nullable public UUID group;
    /** Trouvée par l'Entrepôt : si elle se bloque, il cherche un autre chemin. */
    public boolean smart;
    /** Lancée par un stock minimum : elle finit dans les racks, sans alerte. */
    public boolean quiet;
    /** Terminal de dépôt le plus proche de celui qui commande ; {@code null} : le plus proche de la machine. */
    @Nullable public UUID output;
    /** Pas gardé : relu à chaque passage. */
    public Cause cause = Cause.NONE;
    public Cause told = Cause.NONE;
    /** Dernière panne annoncée, et où en était la commande : un nouvel essai raté ne la redit pas. */
    @Nullable public Cause alarmed;
    public long alarmedAt;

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
        o.group = group;
        o.smart = smart;
        o.quiet = quiet;
        o.output = output;
        o.cause = cause;
        o.told = told;
        o.alarmed = alarmed;
        o.alarmedAt = alarmedAt;
        return o;
    }

    /** Résultats par tour. */
    public long each() {
        return card.gives().get(card.result().key());
    }

    public long wanted() {
        return card.expected(runs);
    }

    /**
     * Tours encore à lancer. Au hasard, on relance tant que le compte n'y est pas : seul ce qui est sorti est sûr.
     *
     * @param held résultats faits ou à venir dans les postes
     */
    public long left(long held) {
        return card.random() ? card.runsFor(wanted() - made - held) : Lots.left(wanted(), made, held, each());
    }

    /** Une panne qu'on n'a pas encore dite ; elle est dite maintenant. */
    public boolean alarm() {
        if (group != null || cancelled || !cause.alarming() || cause == alarmed && made == alarmedAt) {
            return false;
        }
        alarmed = cause;
        alarmedAt = made;
        return true;
    }

    /** Un joueur l'attend : elle va au Terminal de dépôt, et il est prévenu. */
    public boolean awaited() {
        return group == null && !quiet;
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
        if (group != null) {
            t.putUUID("Group", group);
        }
        t.putBoolean("Smart", smart);
        t.putBoolean("Quiet", quiet);
        if (output != null) {
            t.putUUID("Output", output);
        }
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
        o.group = t.hasUUID("Group") ? t.getUUID("Group") : null;
        o.smart = t.getBoolean("Smart");
        o.quiet = t.getBoolean("Quiet");
        o.output = t.hasUUID("Output") ? t.getUUID("Output") : null;
        return o;
    }
}
