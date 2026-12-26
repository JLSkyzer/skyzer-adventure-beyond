package fr.eriniumgroup.skyzer.essentials.command;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.persistence.AtomicFiles;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Table des commandes d'Erinium (config/erinium_rank_renewed/command_mapping.json) : chaque racine du mod y est
 * attribuée à {@code skyzer_beyond}, pour qu'un seul nœud (skyzer_beyond.command.home) gouverne la commande.
 * Jamais d'entrée existante modifiée ; JSON invalide : fichier intact.
 */
public final class EriniumCommandMapping {

    public static final String MOD = "skyzer_beyond";
    private static final Set<String> ROOTS = new LinkedHashSet<>();

    private EriniumCommandMapping() {}

    /** Chaque système du mod déclare ses racines depuis son {@code init}. */
    public static synchronized void addRoots(String... roots) {
        ROOTS.addAll(java.util.List.of(roots));
    }

    public static synchronized Set<String> roots() {
        return Set.copyOf(ROOTS);
    }

    /** Contenu à écrire, ou vide s'il n'y a rien à ajouter ou si le JSON est invalide. */
    public static Optional<String> merge(String existingJsonOrNull, Collection<String> roots) {
        JsonObject o;
        if (existingJsonOrNull == null) {
            o = new JsonObject();
            o.addProperty("formatVersion", 1);
            o.addProperty("defaultModId", "minecraft");
            JsonObject prefixes = new JsonObject();
            prefixes.addProperty("/", "worldedit");
            o.add("prefixes", prefixes);
            JsonObject commands = new JsonObject();
            commands.addProperty("worldedit", "worldedit");
            commands.addProperty("we", "worldedit");
            commands.addProperty("rank", "erinium_rank_renewed");
            o.add("commands", commands);
        } else {
            try {
                JsonElement e = JsonParser.parseString(existingJsonOrNull);
                if (!e.isJsonObject()) {
                    return Optional.empty();
                }
                o = e.getAsJsonObject();
            } catch (RuntimeException ex) {
                return Optional.empty();
            }
        }
        if (!o.has("commands") || !o.get("commands").isJsonObject()) {
            if (existingJsonOrNull != null) {
                return Optional.empty();
            }
        }
        JsonObject commands = o.getAsJsonObject("commands");
        boolean changed = existingJsonOrNull == null;
        for (String r : roots) {
            if (!commands.has(r)) {
                commands.addProperty(r, MOD);
                changed = true;
            }
        }
        if (!changed) {
            return Optional.empty();
        }
        return Optional.of(new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(o));
    }

    /** À {@code FMLCommonSetupEvent}, après tous les {@code init} : Erinium lit le fichier une seule fois. */
    public static void sync() {
        Path file = FMLPaths.CONFIGDIR.get().resolve("erinium_rank_renewed").resolve("command_mapping.json");
        try {
            String current = Files.exists(file) ? Files.readString(file) : null;
            Optional<String> next = merge(current, roots());
            if (next.isPresent()) {
                AtomicFiles.write(file, next.get());
            } else if (current != null) {
                try {
                    JsonParser.parseString(current);
                } catch (RuntimeException e) {
                    SkyzerBeyond.LOGGER.error("[skyzer_beyond] Erinium's command_mapping.json is unreadable: left untouched, the mod's commands will stay under minecraft.command.*");
                }
            }
        } catch (IOException e) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] command_mapping.json: {}", e.toString());
        }
    }
}
