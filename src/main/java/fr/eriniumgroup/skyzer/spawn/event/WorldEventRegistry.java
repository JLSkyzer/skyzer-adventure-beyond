package fr.eriniumgroup.skyzer.spawn.event;

import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Liste des événements du monde : consultation seulement (Pylône, rumeurs, compte à rebours). */
public final class WorldEventRegistry {

    private static final Map<String, WorldEventType> TYPES = new LinkedHashMap<>();

    private WorldEventRegistry() {}

    public static synchronized void register(WorldEventType type) {
        if (TYPES.putIfAbsent(type.id(), type) != null) {
            throw new IllegalStateException("événement déjà enregistré : " + type.id());
        }
    }

    public static synchronized void unregister(String id) {
        TYPES.remove(id);
    }

    public static synchronized Optional<WorldEventType> get(String id) {
        return Optional.ofNullable(TYPES.get(id));
    }

    public static synchronized List<String> ids() {
        return List.copyOf(TYPES.keySet());
    }

    public static List<WorldEventStatus> statuses(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        List<WorldEventType> types;
        synchronized (WorldEventRegistry.class) {
            types = new ArrayList<>(TYPES.values());
        }
        List<WorldEventStatus> out = new ArrayList<>();
        for (WorldEventType t : types) {
            long left = Math.max(0, t.nextStartTick() - now);
            out.add(new WorldEventStatus(t.id(), t.dimension().location().toString(), WorldEventStatus.of(t.running(), t.nextStartTick(), now), left));
        }
        return List.copyOf(out);
    }
}
