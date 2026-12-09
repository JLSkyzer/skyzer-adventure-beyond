package fr.eriniumgroup.skyzer.essentials.warp;

import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Le codec complet (ItemStack) passe en GameTest ; ici seulement la règle du nom, sans amorçage de Minecraft. */
class WarpCodecTest {

    @Test
    void nomValideAccepte() {
        assertTrue(WarpName.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("arche_nord_2")).result().isPresent());
    }

    @Test
    void nomInvalideRefuse() {
        for (String s : new String[]{"Mon Warp", "", "a-b", "A", "x".repeat(33)}) {
            assertTrue(WarpName.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive(s)).result().isEmpty(), s);
        }
    }
}
