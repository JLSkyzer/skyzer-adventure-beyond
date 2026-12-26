package fr.eriniumgroup.skyzer.domain;

import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DomainRulesTest {

    private static final long BEACON = ChunkPos.asLong(10, -4);

    private static long c(int x, int z) {
        return ChunkPos.asLong(x, z);
    }

    /** prix(n) = base × (1 + pas × n), n chunks déjà achetés. */
    @Test
    void prixCroissant() {
        assertEquals(10_000, DomainRules.price(10_000, .05, 0));
        assertEquals(10_500, DomainRules.price(10_000, .05, 1));
        assertEquals(20_000, DomainRules.price(10_000, .05, 20));
        assertEquals(10_000 + 10_500 + 11_000, DomainRules.price(10_000, .05, 0, 3));
        assertEquals(0, DomainRules.price(10_000, .05, 7, 0));
    }

    /** Jamais plus que le prix payé, arrondi vers le bas : libérer et racheter ne rapporte rien. */
    @Test
    void remboursement() {
        assertEquals(5_000, DomainRules.refund(10_000, .5));
        assertEquals(0, DomainRules.refund(1, .5));
        assertTrue(DomainRules.refund(10_000, 7) <= 10_000);
    }

    @Test
    void noyauDeNeufChunks() {
        Set<Long> core = DomainRules.core(10, -4);
        assertEquals(9, core.size());
        assertTrue(core.contains(BEACON) && core.contains(c(9, -5)) && core.contains(c(11, -3)));
        assertTrue(DomainRules.connected(core, BEACON));
    }

    /** Une diagonale ne relie pas ; un pont ne se libère pas tant qu'il porte quelque chose. */
    @Test
    void jamaisCoupeEnDeux() {
        Set<Long> land = new HashSet<>(DomainRules.core(10, -4));
        land.add(c(12, -2));
        assertFalse(DomainRules.connected(land, BEACON));
        land.add(c(12, -3));
        assertTrue(DomainRules.connected(land, BEACON));
        assertFalse(DomainRules.canRelease(land, List.of(c(12, -3)), BEACON));
        assertTrue(DomainRules.canRelease(land, List.of(c(12, -2)), BEACON));
        assertTrue(DomainRules.canRelease(land, List.of(c(12, -3), c(12, -2)), BEACON));
        assertFalse(DomainRules.canRelease(land, List.of(BEACON), BEACON));
    }

    @Test
    void droits() {
        for (AccessLevel l : AccessLevel.values()) {
            assertTrue(DomainRules.allows(Relation.OWNER, false, l, false), "le propriétaire peut tout, même à « " + l + " »");
            assertTrue(DomainRules.allows(Relation.STRANGER, false, l, true), "une autorisation nommée passe devant le niveau");
            assertEquals(l == AccessLevel.EVERYONE, DomainRules.allows(Relation.STRANGER, true, l, false));
        }
        assertFalse(DomainRules.allows(Relation.MEMBER, true, AccessLevel.NOBODY, false));
        assertTrue(DomainRules.allows(Relation.MEMBER, true, AccessLevel.MEMBERS, false));
        assertFalse(DomainRules.allows(Relation.MEMBER, false, AccessLevel.MEMBERS, false), "le rang ne construit pas");
        assertFalse(DomainRules.allows(Relation.MEMBER, false, AccessLevel.ALLIES, false), "le rang passe devant le niveau");
        assertFalse(DomainRules.allows(Relation.ALLY, true, AccessLevel.MEMBERS, false));
        assertTrue(DomainRules.allows(Relation.ALLY, false, AccessLevel.ALLIES, false));
    }

    @Test
    void autorisationDatee() {
        Domain.Grant g = new Domain.Grant("Ami", java.util.EnumSet.of(DomainAction.BUILD), 1_000);
        assertTrue(g.covers(DomainAction.BUILD, 999));
        assertFalse(g.covers(DomainAction.BUILD, 1_000));
        assertFalse(g.covers(DomainAction.CONTAINER, 0));
        assertTrue(new Domain.Grant("Ami", java.util.EnumSet.of(DomainAction.BUILD), 0).covers(DomainAction.BUILD, Long.MAX_VALUE));
    }

    @Test
    void machines() {
        DomainOwner me = DomainOwner.player(new UUID(0, 1)), crew = DomainOwner.crew(new UUID(0, 1));
        assertTrue(DomainRules.machineAllowed(me, me));
        assertFalse(DomainRules.machineAllowed(null, me), "machine en terre libre");
        assertFalse(DomainRules.machineAllowed(crew, me), "même numéro, mais Équipage");
    }
}
