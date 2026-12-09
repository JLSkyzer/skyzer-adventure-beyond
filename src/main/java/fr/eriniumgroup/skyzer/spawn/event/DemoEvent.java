package fr.eriniumgroup.skyzer.spawn.event;

import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** Événement de démonstration (critère 58) tant que les vrais événements ne sont pas livrés : message global puis 1 200 ticks « en cours ». */
public final class DemoEvent implements WorldEventType {

    public static final String ID = "skyzer_beyond:demo_event";
    private static final long DURATION = 1_200;
    private long endsAt = -1;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public ResourceKey<Level> dimension() {
        return Level.OVERWORLD;
    }

    @Override
    public void start(ServerLevel level) {
        endsAt = level.getGameTime() + DURATION;
        level.getServer().getPlayerList().broadcastSystemMessage(Texts.tr("event.demo_event.started"), false);
    }

    @Override
    public boolean running() {
        return endsAt >= 0 && lastKnownTime() < endsAt;
    }

    private long lastKnownTime() {
        var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        return server == null ? Long.MAX_VALUE : server.overworld().getGameTime();
    }

    @Override
    public long nextStartTick() {
        return 0;
    }
}
