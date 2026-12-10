package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.schem.SchemFile;
import fr.eriniumgroup.skyzer.schem.SchemLibrary;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;

/** Les structures de la Cité, telles qu'elles sont livrées dans le jar. */
final class CitySchems {

    private CitySchems() {}

    static SchemFile load(GameTestHelper h, String name) {
        return SchemLibrary.get("city/" + name)
                .orElseThrow(() -> new GameTestAssertException("structure introuvable : city/" + name));
    }
}
