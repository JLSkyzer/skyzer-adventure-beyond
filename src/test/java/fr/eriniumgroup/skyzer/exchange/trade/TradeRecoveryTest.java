package fr.eriniumgroup.skyzer.exchange.trade;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TradeRecoveryTest {

    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2);

    private static Map<UUID, List<String>> escrow() {
        Map<UUID, List<String>> m = new LinkedHashMap<>();
        m.put(A, List.of("diamant"));
        m.put(B, List.of("fer"));
        return m;
    }

    @Test
    void sansMarqueChacunReprendSesObjets() {
        assertEquals(escrow(), TradeRecovery.plan(escrow(), Map.of()));
    }

    @Test
    void retourDejaRecuNEstPasRedonne() {
        var marks = Map.of(A, new TradeRecovery.Mark<String>(false, List.of(), List.of()));
        assertEquals(Map.of(B, List.of("fer")), TradeRecovery.plan(escrow(), marks));
    }

    @Test
    void echangeConcluLAutreRecoitCeQuiLuiRevient() {
        // La garde du disque est périmée : la marque dit ce que B devait vraiment recevoir.
        var marks = Map.of(A, new TradeRecovery.Mark<>(true, List.of(), List.of("terre")));
        assertEquals(Map.of(B, List.of("terre")), TradeRecovery.plan(escrow(), marks));
    }

    @Test
    void echangeConcluEtMarqueChezLesDeux() {
        var marks = Map.of(A, new TradeRecovery.Mark<>(true, List.of(), List.of("diamant")),
                B, new TradeRecovery.Mark<>(true, List.of(), List.of("fer")));
        assertEquals(Map.of(), TradeRecovery.plan(escrow(), marks));
    }

    @Test
    void seulLeSurplusPartiAuCourrierEstRedonne() {
        var marks = Map.of(A, new TradeRecovery.Mark<>(false, List.of("emeraude"), List.of()));
        assertEquals(Map.of(A, List.of("emeraude"), B, List.of("fer")), TradeRecovery.plan(escrow(), marks));
    }
}
