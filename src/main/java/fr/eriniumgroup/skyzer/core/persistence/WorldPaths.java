package fr.eriniumgroup.skyzer.core.persistence;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

/** Dossier de données du mod dans le monde : {@code <monde>/skyzer_beyond/}. */
public final class WorldPaths {

    private static final Pattern SYSTEM = Pattern.compile("[a-z0-9_]{1,32}");

    private WorldPaths() {}

    public static Path root(MinecraftServer server) {
        return create(server.getWorldPath(LevelResource.ROOT).resolve("skyzer_beyond"));
    }

    public static Path of(MinecraftServer server, String system) {
        if (system == null || !SYSTEM.matcher(system).matches()) {
            throw new IllegalArgumentException("nom de système invalide : " + system);
        }
        return create(root(server).resolve(system));
    }

    private static Path create(Path p) {
        try {
            Files.createDirectories(p);
        } catch (IOException e) {
            throw new IllegalStateException("impossible de créer " + p, e);
        }
        return p;
    }
}
