package fr.eriniumgroup.skyzer.world.ruin;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraftforge.eventbus.api.Event;

/** Bus Forge : la dernière Sentinelle d'une Ruine vient de tomber sous les coups d'un joueur (une seule fois). */
public final class RuinRestoredEvent extends Event {

    private final ServerLevel level;
    private final BoundingBox box;
    private final ResourceLocation structureId;
    private final ServerPlayer player;

    public RuinRestoredEvent(ServerLevel level, BoundingBox box, ResourceLocation structureId, ServerPlayer player) {
        this.level = level;
        this.box = box;
        this.structureId = structureId;
        this.player = player;
    }

    public ServerLevel level() {
        return level;
    }

    public BoundingBox box() {
        return box;
    }

    public ResourceLocation structureId() {
        return structureId;
    }

    public ServerPlayer player() {
        return player;
    }
}
