package fr.eriniumgroup.skyzer.actionlog.lookup;

import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import fr.eriniumgroup.skyzer.actionlog.ActionType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ResultFormatterTest {

    @Test void prise() {
        ActionRecord r = new ActionRecord(1_000, ActionType.ITEM_TAKE, 4, 5, 6, null, "Steve", "minecraft:iron_ingot", 12, "");
        Component item = Component.literal("fer");
        TranslatableContents line = (TranslatableContents) ResultFormatter.line(r, 61_000, x -> item).getContents();
        assertEquals("skyzer_beyond.actionlog.line.take", line.getKey());
        TranslatableContents ago = (TranslatableContents) ((Component) line.getArgs()[0]).getContents();
        assertEquals("skyzer_beyond.format.duration.minutes", ago.getKey());
        assertEquals("Steve", line.getArgs()[1]);
        assertEquals(12, line.getArgs()[2]);
        assertEquals(item, line.getArgs()[3]);
    }
}
