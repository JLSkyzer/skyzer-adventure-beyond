package fr.eriniumgroup.skyzer.essentials.nick;

import net.minecraft.ChatFormatting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NickFormatTest {
    @Test void couleursRefuseesSansPermission() {
        assertEquals("skyzer_beyond.essentials.nick.invalid", NickFormat.parse("&cRouge", false, false).errorKey());
    }

    @Test void couleursAccepteesAvecPermission() {
        var r = NickFormat.parse("&cRouge", true, false);
        assertEquals("Rouge", r.plain());
        assertEquals(ChatFormatting.RED.getColor(), r.component().orElseThrow().getSiblings().get(0).getStyle().getColor().getValue());
    }

    @Test void styleSansPermissionFormat() {
        assertNotNull(NickFormat.parse("&lGras", true, false).errorKey());
    }

    @Test void longueur() {
        assertNotNull(NickFormat.parse("ab", true, true).errorKey());
        assertNotNull(NickFormat.parse("a".repeat(17), true, true).errorKey());
    }

    @Test void caracteresInterdits() {
        assertNotNull(NickFormat.parse("Jean Pierre", true, true).errorKey());
        assertNotNull(NickFormat.parse("\u00c9lise", true, true).errorKey());
    }
}
