package fr.eriniumgroup.skyzer.world.ruin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.Event;

/** Bus Forge : un joueur vient de piller une Ruine pour la première fois. */
public final class RuinPillagedEvent extends Event {

    private final ServerLevel level;
    private final RuinKey ruin;
    private final ServerPlayer player;

    public RuinPillagedEvent(ServerLevel level, RuinKey ruin, ServerPlayer player) {
        this.level = level;
        this.ruin = ruin;
        this.player = player;
    }

    public ServerLevel level() {
        return level;
    }

    public RuinKey ruin() {
        return ruin;
    }

    public ServerPlayer player() {
        return player;
    }
}
