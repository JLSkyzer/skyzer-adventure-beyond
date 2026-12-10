package fr.eriniumgroup.skyzer.schem;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SchemStructureCodecTest {

    private static <T> T decode(com.mojang.serialization.Codec<T> codec, String json) {
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow(false, s -> fail(s));
    }

    @Test
    void allerRetour() {
        SchemStructure.PieceSpec p = decode(SchemStructure.PieceSpec.CODEC, "{\"schem\":\"test/mini_v2\",\"offset\":[4,0,-3],\"weight\":3,\"slot\":\"tour\"}");
        assertEquals("test/mini_v2", p.schem());
        assertEquals(3, p.weight());
        assertEquals("tour", p.slot());
        JsonElement re = SchemStructure.PieceSpec.CODEC.encodeStart(JsonOps.INSTANCE, p).getOrThrow(false, s -> fail(s));
        assertEquals(p, decode(SchemStructure.PieceSpec.CODEC, re.toString()));

        SchemStructure.HeightSpec h = decode(SchemStructure.HeightSpec.CODEC, "{\"type\":\"below_surface\",\"value\":5}");
        assertEquals(h, decode(SchemStructure.HeightSpec.CODEC, SchemStructure.HeightSpec.CODEC.encodeStart(JsonOps.INSTANCE, h).getOrThrow(false, s -> fail(s)).toString()));
        assertEquals("surface", decode(SchemStructure.HeightSpec.CODEC, "{}").type());

        SchemStructure.AvoidSpec a = decode(SchemStructure.AvoidSpec.CODEC, "{\"radius_chunks\":8,\"sets\":[\"#skyzer_beyond:ruins_avoid\",\"minecraft:villages\"]}");
        assertEquals(8, a.radiusChunks());
        assertEquals(2, a.sets().size());
        assertEquals(a, decode(SchemStructure.AvoidSpec.CODEC, SchemStructure.AvoidSpec.CODEC.encodeStart(JsonOps.INSTANCE, a).getOrThrow(false, s -> fail(s)).toString()));
    }

    @Test
    void modeDeTerrain() {
        assertEquals(TerrainMode.BEARD, decode(TerrainMode.CODEC, "\"beard\""));
        assertEquals("encapsulated", TerrainMode.CODEC.encodeStart(JsonOps.INSTANCE, TerrainMode.ENCAPSULATED).getOrThrow(false, s -> fail(s)).getAsString());
    }
}
