package fr.eriniumgroup.skyzer.client.screens.loading;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.persistence.AtomicFiles;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Un {@code fml.toml} qui nomme notre fournisseur alors que son jar a disparu : FML ouvre alors une fenêtre nue.
 * Le mod rend la fenêtre de Forge pour le lancement suivant.
 */
public final class FmlTomlRepair {

    private static final Pattern PROVIDER =
            Pattern.compile("(?m)^([ \\t]*earlyWindowProvider[ \\t]*=[ \\t]*)([\"'])skyzer_beyond\\2");

    private FmlTomlRepair() {}

    /** Le texte réparé, sans BOM ; les autres lignes sont rendues telles quelles. */
    public static String repair(String toml) {
        String text = toml.startsWith("\uFEFF") ? toml.substring(1) : toml;
        return PROVIDER.matcher(text).replaceAll("$1\"fmlearlywindow\"");
    }

    public static void checkAndRepair(Path gameDir) {
        // le jar présent mais invisible d'ici ne doit pas être débranché : on regarde aussi le dossier mods
        if (EarlyBridge.providerLoaded() || serviceJarInstalled(gameDir)) {
            return;
        }
        Path file = gameDir.resolve("config").resolve("fml.toml");
        try {
            if (!Files.isRegularFile(file)) {
                return;
            }
            String before = Files.readString(file, StandardCharsets.UTF_8);
            String after = repair(before);
            if (!after.equals(before) && PROVIDER.matcher(before.replace("\uFEFF", "")).find()) {
                AtomicFiles.write(file, after);
                SkyzerBeyond.LOGGER.warn("[skyzer_beyond] fml.toml nommait un écran de chargement absent : "
                        + "fenêtre de Forge au prochain lancement");
            }
        } catch (IOException | RuntimeException e) {
            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] fml.toml non réparé", e);
        }
    }

    private static boolean serviceJarInstalled(Path gameDir) {
        try (Stream<Path> mods = Files.list(gameDir.resolve("mods"))) {
            return mods.anyMatch(p -> p.getFileName().toString().startsWith("skyzer_beyond-earlywindow")
                    && p.getFileName().toString().endsWith(".jar"));
        } catch (IOException e) {
            return false;
        }
    }
}
