package fr.eriniumgroup.skyzer.sceau;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.Event;

/**
 * Publié une fois pour chaque joueur qui entre en jeu, Sceau actif ou non ; c'est le seul signal d'entrée réelle sur
 * lequel les autres systèmes s'abonnent.
 */
public final class SceauAuthenticatedEvent extends Event {

    private final ServerPlayer player;
    private final boolean sceauActive;
    private final boolean newAccount;
    private final boolean viaSession;

    public SceauAuthenticatedEvent(ServerPlayer player, boolean sceauActive, boolean newAccount, boolean viaSession) {
        this.player = player;
        this.sceauActive = sceauActive;
        this.newAccount = newAccount;
        this.viaSession = viaSession;
    }

    public ServerPlayer getPlayer() {
        return player;
    }

    /** Faux : le Sceau ne s'appliquait pas à cette connexion. */
    public boolean sceauActive() {
        return sceauActive;
    }

    /** Vrai seulement pour une inscription Sceau. */
    public boolean isNewAccount() {
        return newAccount;
    }

    /** Vrai seulement pour une entrée par session de 12 h. */
    public boolean viaSession() {
        return viaSession;
    }
}
