package fr.eriniumgroup.skyzer.actionlog;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.EnumSet;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActionRecordCodecTest {

    private static ActionRecord allerEtRetour(ActionRecord r) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        ActionRecordCodec.write(new DataOutputStream(b), r);
        return ActionRecordCodec.read(new DataInputStream(new ByteArrayInputStream(b.toByteArray())));
    }

    @Test void allerRetour() throws IOException {
        ActionRecord r = new ActionRecord(1_765_000_000_000L, ActionType.ITEM_TAKE, -1234, 70, 98765,
                UUID.fromString("00000000-0000-0000-0000-000000000001"), "Steve", "minecraft:iron_ingot", 12, "nbt");
        assertEquals(r, allerEtRetour(r));
    }

    @Test void acteurSansUuid() throws IOException {
        ActionRecord r = new ActionRecord(5L, ActionType.EXPLOSION, 0, -60, 0, null, "#minecraft:creeper",
                "minecraft:stone", 1, "#minecraft:creeper");
        assertEquals(r, allerEtRetour(r));
    }

    @Test void chaineTronquee() throws IOException {
        ActionRecord r = new ActionRecord(5L, ActionType.STAFF_COMMAND, 0, 0, 0, null, "#console", "a".repeat(1000), 1, "");
        assertEquals(256, allerEtRetour(r).target().length());
    }

    @Test void regions() {
        assertEquals(Regions.key(0, 0), Regions.key(511, 511));
        assertNotEquals(Regions.key(511, 0), Regions.key(512, 0));
        assertNotEquals(Regions.key(-1, 0), Regions.key(0, 0));
        assertEquals(4, Regions.keysAround(512, 512, 10).size());
    }

    @Test void alias() {
        assertEquals(EnumSet.of(ActionType.CONTAINER_OPEN, ActionType.ITEM_TAKE, ActionType.ITEM_PUT),
                ActionType.parseAliases("container"));
        assertEquals(EnumSet.of(ActionType.BLOCK_BREAK, ActionType.PLAYER_DEATH), ActionType.parseAliases("break,death"));
        assertTrue(ActionType.parseAliases("inconnu").isEmpty());
        assertTrue(ActionType.parseAliases("break,inconnu").isEmpty());
    }
}
