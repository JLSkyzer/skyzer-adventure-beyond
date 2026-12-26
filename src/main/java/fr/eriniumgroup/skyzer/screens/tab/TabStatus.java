package fr.eriniumgroup.skyzer.screens.tab;

import fr.eriniumgroup.skyzer.crew.Crest;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * Ce que la liste des joueurs montre et que le client ne sait pas seul : où est chacun, son Équipage, et la charge du serveur.
 *
 * @param tickMs durée moyenne d'un tour du serveur ; négative : le serveur ne la montre pas à ce joueur
 */
public record TabStatus(int maxPlayers, float tickMs, List<Player> players, List<World> worlds) {

    /** Un serveur tient 20 tours par seconde, soit 50 ms chacun. */
    public static final float TICK_BUDGET = 50f;

    public record Player(UUID id, ResourceLocation dimension, int level, int hours, String crew, int color, @Nullable Crest crest) {}

    public record World(ResourceLocation id, float tickMs) {}

    public static float tps(float tickMs) {
        return Math.min(20f, 1000f / Math.max(0.01f, tickMs));
    }

    void encode(FriendlyByteBuf b) {
        b.writeVarInt(maxPlayers);
        b.writeFloat(tickMs);
        b.writeCollection(players, (o, p) -> {
            o.writeUUID(p.id());
            o.writeResourceLocation(p.dimension());
            o.writeVarInt(p.level());
            o.writeVarInt(p.hours());
            o.writeUtf(p.crew(), 32);
            o.writeInt(p.color());
            o.writeNullable(p.crest(), (x, c) -> x.writeNbt(c.save()));
        });
        b.writeCollection(worlds, (o, w) -> {
            o.writeResourceLocation(w.id());
            o.writeFloat(w.tickMs());
        });
    }

    static TabStatus decode(FriendlyByteBuf b) {
        return new TabStatus(b.readVarInt(), b.readFloat(),
                b.readList(i -> new Player(i.readUUID(), i.readResourceLocation(), i.readVarInt(), i.readVarInt(), i.readUtf(32),
                        i.readInt(), i.readNullable(x -> Crest.load(x.readNbt())))),
                b.readList(i -> new World(i.readResourceLocation(), i.readFloat())));
    }
}
