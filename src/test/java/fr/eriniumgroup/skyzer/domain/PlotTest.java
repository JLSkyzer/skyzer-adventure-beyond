package fr.eriniumgroup.skyzer.domain;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static fr.eriniumgroup.skyzer.domain.UpkeepRules.DAY;
import static fr.eriniumgroup.skyzer.domain.UpkeepRules.WEEK;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlotTest {

    private static final UUID TENANT = new UUID(0, 1), GUEST = new UUID(0, 2), OTHER = new UUID(0, 3);

    private static Plot leased() {
        Plot p = new Plot(new UUID(0, 9), "Essai", new BlockPos(5, 70, 5), new BlockPos(0, 64, 0));
        p.holder = TENANT;
        p.paidUntil = WEEK;
        p.leaseEnd = 4 * WEEK;
        p.guests.put(GUEST, "Ami");
        return p;
    }

    @Test
    void lesCoinsSeDonnentDansNImporteQuelOrdre() {
        Plot p = leased();
        assertTrue(p.contains(new BlockPos(0, 64, 0)) && p.contains(new BlockPos(5, 70, 5)) && !p.contains(new BlockPos(6, 70, 5)) && !p.contains(new BlockPos(3, 71, 3)));
    }

    @Test
    void seulsLOccupantEtSesInvitesOntDesDroits() {
        Plot p = leased();
        assertTrue(p.allows(TENANT, DomainAction.BUILD) && p.allows(GUEST, DomainAction.CONTAINER));
        assertFalse(p.allows(OTHER, DomainAction.INTERACT));
        p.graceEnd = 5 * WEEK;
        assertTrue(p.allows(TENANT, DomainAction.CONTAINER));
        assertFalse(p.allows(TENANT, DomainAction.BUILD) || p.allows(GUEST, DomainAction.CONTAINER));
    }

    @Test
    void leLoyerPuisTroisJoursPuisLaFin() {
        Plot p = leased();
        assertEquals(Plot.Step.NONE, p.next(WEEK - 1));
        assertEquals(Plot.Step.RENT_DUE, p.next(WEEK));
        assertEquals(Plot.Step.RENT_DUE, p.next(WEEK + 3 * DAY - 1));
        assertEquals(Plot.Step.END_UNPAID, p.next(WEEK + 3 * DAY));
        p.paidUntil = 5 * WEEK;
        assertEquals(Plot.Step.END_LEASE, p.next(4 * WEEK));
        p.graceEnd = 5 * WEEK;
        assertEquals(Plot.Step.NONE, p.next(5 * WEEK - 1));
        assertEquals(Plot.Step.GRACE_OVER, p.next(5 * WEEK));
    }

    @Test
    void uneParcelleVendueNeRendJamaisRien() {
        Plot p = leased();
        p.sold = true;
        assertEquals(Plot.Step.NONE, p.next(1000 * WEEK));
        assertEquals(Plot.Phase.SOLD, p.phase());
    }

    @Test
    void toutRevientDeLaSauvegarde() {
        Plot p = leased();
        p.offer = Plot.Offer.RENT;
        p.held = 1234;
        Plot q = Plot.load(p.save());
        assertEquals(p.save(), q.save());
        assertEquals(GUEST, q.guests().keySet().iterator().next());
    }
}
