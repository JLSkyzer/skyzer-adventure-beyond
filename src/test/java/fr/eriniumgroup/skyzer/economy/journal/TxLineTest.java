package fr.eriniumgroup.skyzer.economy.journal;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.eriniumgroup.skyzer.economy.TxType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TxLineTest {
    @Test void ligneDePaiement() {
        UUID a = new UUID(0, 1), b = new UUID(0, 2);
        String l = TxLine.format(Instant.parse("2026-12-09T14:03:12.345Z"), TxType.PAY,
                new TxLine.Party(a, "Steve", 8_950), new TxLine.Party(b, "Alex", 1_050), 1_050, "pay");
        JsonObject o = JsonParser.parseString(l).getAsJsonObject();
        assertEquals("2026-12-09T14:03:12.345Z", o.get("t").getAsString());
        assertEquals("PAY", o.get("type").getAsString());
        assertEquals(8_950, o.getAsJsonObject("from").get("after").getAsLong());
        assertEquals("Alex", o.getAsJsonObject("to").get("name").getAsString());
        assertEquals(1_050, o.get("cents").getAsLong());
        assertFalse(l.contains("\n"));
    }

    @Test void referenceEchappee() {
        String l = TxLine.format(Instant.EPOCH, TxType.ADMIN, null, new TxLine.Party(new UUID(0, 3), "X", 1), 1, "a\"b\nc");
        assertEquals("a\"b\nc", JsonParser.parseString(l).getAsJsonObject().get("ref").getAsString());
        assertFalse(l.contains("\n"));
    }

    @Test void ordreDesTypesDuContrat() {
        assertEquals(List.of("PAY", "SHOP_BUY", "SHOP_SELL", "ETAL", "ORDER", "TRADE", "DEPOSIT", "WITHDRAW", "REWARD", "ADMIN", "FEE", "TAX", "CREW", "DOMAIN", "RENT"),
                Arrays.stream(TxType.values()).map(Enum::name).toList());
    }
}
