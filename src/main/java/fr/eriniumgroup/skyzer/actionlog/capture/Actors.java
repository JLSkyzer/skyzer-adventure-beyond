package fr.eriniumgroup.skyzer.actionlog.capture;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Qui a agi : joueur, faux joueur (déployeur…), entité ou personne. */
public final class Actors {

    /**
     * Un faux joueur garde l'UUID qu'il annonce (celui du poseur pour le déployeur de Create) et son nom est mis entre
     * crochets : on ne l'accuse pas d'avoir agi en personne.
     */
    public record Actor(@Nullable UUID id, String name, boolean fake) {
        /** Marque à reporter dans {@code extra}. */
        public String mark() {
            return fake ? "fake" : "";
        }
    }

    private Actors() {}

    public static Actor of(@Nullable Entity e) {
        if (e instanceof FakePlayer f) {
            return new Actor(f.getUUID(), "[" + f.getGameProfile().getName() + "]", true);
        }
        if (e instanceof Player p) {
            return new Actor(p.getUUID(), p.getGameProfile().getName(), false);
        }
        if (e != null) {
            return new Actor(null, "#" + EntityType.getKey(e.getType()), false);
        }
        return new Actor(null, "#unknown", false);
    }
}
