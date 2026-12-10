package fr.eriniumgroup.skyzer.space.city.contract;

import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CityContractPoolsTest {

    @Test
    void lesCiblesHebdomadairesNeSortentPasAuJour() {
        Random random = new Random(1);
        for (int i = 0; i < 400; i++) {
            var t = CityContractPools.draw(ContractPeriod.DAILY, Set.of(), random);
            assertNotNull(t);
            assertFalse(t.weeklyOnly(), t.id());
            long n = CityContractPools.amount(t, random);
            assertTrue(n >= t.min() && n <= t.max(), t.id());
        }
    }

    @Test
    void lesCiblesExcluesNeReviennentPas() {
        Set<String> excluded = new HashSet<>();
        Random random = new Random(2);
        CityContractPools.Target t;
        while ((t = CityContractPools.draw(ContractPeriod.WEEKLY, excluded, random)) != null) {
            assertTrue(excluded.add(t.id()), t.id());
        }
        assertEquals(CityContractPools.MOON.size() + CityContractPools.CITY.size(), excluded.size());
        assertNull(CityContractPools.draw(ContractPeriod.WEEKLY, excluded, random));
    }
}
