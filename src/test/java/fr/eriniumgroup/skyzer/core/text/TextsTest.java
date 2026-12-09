package fr.eriniumgroup.skyzer.core.text;

import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TextsTest {
    @Test void prefixeLaCle() {
        TranslatableContents c = (TranslatableContents) Texts.tr("mail.unread", 3).getContents();
        assertEquals("skyzer_beyond.mail.unread", c.getKey());
        assertArrayEquals(new Object[]{3}, c.getArgs());
    }
}
