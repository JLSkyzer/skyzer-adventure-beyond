package fr.eriniumgroup.skyzer.essentials.world;

import net.minecraft.network.chat.Component;
import net.minecraftforge.eventbus.api.Event;

/** Posté sur le bus Forge après l'envoi d'une annonce à tous ; le Pylône actif (M12bis) s'y abonne. Non annulable. */
public class BroadcastEvent extends Event {

    private final Component message;
    private final String senderName;
    private final long gameTime;

    public BroadcastEvent(Component message, String senderName, long gameTime) {
        this.message = message;
        this.senderName = senderName;
        this.gameTime = gameTime;
    }

    public Component message() {
        return message;
    }

    public String senderName() {
        return senderName;
    }

    public long gameTime() {
        return gameTime;
    }
}
