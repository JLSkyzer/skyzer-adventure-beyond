package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.schem.SchemFile;
import fr.eriniumgroup.skyzer.schem.SchemLibrary;
import fr.eriniumgroup.skyzer.schem.SchemReader;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Les structures de la Cité tant qu'elles ne sont pas validées : lues dans le jar si elles y sont, sinon dans
 * {@code art/modeles/cite/schem} du dépôt (le serveur de GameTests tourne dans {@code run-gametest/}).
 */
final class CitySchems {

    private CitySchems() {}

    static SchemFile load(GameTestHelper h, String name) {
        var shipped = SchemLibrary.get("city/" + name);
        if (shipped.isPresent()) {
            return shipped.get();
        }
        Path file = FMLPaths.GAMEDIR.get().toAbsolutePath().getParent()
                .resolve("art/modeles/cite/schem/city/" + name + ".schem");
        try (InputStream in = Files.newInputStream(file)) {
            return SchemReader.read(in);
        } catch (IOException e) {
            throw new GameTestAssertException("structure introuvable : " + file);
        }
    }
}
