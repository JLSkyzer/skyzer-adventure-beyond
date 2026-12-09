package fr.eriniumgroup.skyzer.client.web;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ItemIconsKeyTest {

    @Test
    void hashStable() {
        String h = ItemIcons.nbtHash("{Damage:0}");
        assertEquals(h, ItemIcons.nbtHash("{Damage:0}"));
        assertTrue(h.matches("[0-9a-f]{16}"));
        assertNotEquals(h, ItemIcons.nbtHash("{Damage:1}"));
    }

    @Test
    void url() {
        assertEquals("mod://skyzer_beyond/icon/create/cogwheel", ItemIcons.iconUrl("create:cogwheel", null));
        String h = ItemIcons.nbtHash("{a:1}");
        String url = ItemIcons.iconUrl("create:cogwheel", h);
        assertEquals("mod://skyzer_beyond/icon/create/cogwheel?nbt=" + h, url);
        assertTrue(WebPages.isAllowed(url));
        assertTrue(WebPages.isAllowed(ItemIcons.iconUrl("create:cogwheel", null)));
    }
}
