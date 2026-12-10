package fr.eriniumgroup.skyzer.exchange.trade;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Un échange ouvert entre deux joueurs. Les objets sont dans la {@link TradeEscrowData}, pas ici. */
public final class TradeSession {

    private final UUID id = UUID.randomUUID();
    private final UUID a;
    private final UUID b;
    final TradeState state;
    /** Montants offerts, en centimes : annoncés seulement, vérifiés et déplacés à la conclusion. */
    final long[] money = new long[2];
    /** Dernier contenu connu de chaque garde, pour voir toute modification quelle que soit sa voie. */
    final List<List<ItemStack>> seen = new ArrayList<>(List.of(new ArrayList<>(), new ArrayList<>()));
    /** Dernier état envoyé à chaque page, base de la différence suivante. */
    final JsonObject[] sent = new JsonObject[2];
    final JsonObject[] lastPatch = new JsonObject[2];
    final String[] message = new String[2];
    int revision = 1;
    int patchCount;
    boolean closed;

    TradeSession(UUID a, UUID b, int relockTicks) {
        this.a = a;
        this.b = b;
        this.state = new TradeState(relockTicks);
        for (List<ItemStack> l : seen) {
            for (int i = 0; i < TradeEscrowData.SIZE; i++) {
                l.add(ItemStack.EMPTY);
            }
        }
    }

    public UUID id() {
        return id;
    }

    public UUID playerA() {
        return a;
    }

    public UUID playerB() {
        return b;
    }

    public UUID other(UUID player) {
        return player.equals(a) ? b : a;
    }

    int index(UUID player) {
        return player.equals(a) ? 0 : 1;
    }

    public TradeState.Side side(UUID player) {
        return player.equals(a) ? TradeState.Side.A : TradeState.Side.B;
    }

    public TradeState.Status status(UUID player) {
        return state.status(side(player));
    }

    public long money(UUID player) {
        return money[index(player)];
    }

    /** Numéro de l'offre affichée : toute modification le change, et une validation d'un autre numéro est refusée. */
    public int revision() {
        return revision;
    }

    public boolean closed() {
        return closed;
    }

    /** Nombre de différences envoyées, et la dernière reçue par ce joueur (essais). */
    public int patchCount() {
        return patchCount;
    }

    /** Dernier état complet envoyé à la page de ce joueur (essais). */
    public JsonObject lastSent(UUID player) {
        return sent[index(player)];
    }

    public JsonObject lastPatch(UUID player) {
        return lastPatch[index(player)];
    }

    /** Différence JSON Merge Patch ; les valeurs {@code $text} et {@code $item} sont prises en bloc. */
    static JsonObject diff(JsonObject previous, JsonObject current) {
        JsonObject out = new JsonObject();
        for (var e : current.entrySet()) {
            var old = previous.get(e.getKey());
            var now = e.getValue();
            if (now.equals(old)) {
                continue;
            }
            if (old != null && old.isJsonObject() && now.isJsonObject() && !now.getAsJsonObject().has("$text")
                    && !now.getAsJsonObject().has("$item")) {
                out.add(e.getKey(), diff(old.getAsJsonObject(), now.getAsJsonObject()));
            } else {
                out.add(e.getKey(), now);
            }
        }
        for (var e : previous.entrySet()) {
            if (!current.has(e.getKey())) {
                out.add(e.getKey(), JsonNull.INSTANCE);
            }
        }
        return out;
    }
}
