package fr.eriniumgroup.skyzer.crew;

import fr.eriniumgroup.skyzer.crew.contract.CrewContractMath;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CrewRulesTest {

    private static final List<String> FORBIDDEN = List.of("admin", "modérateur");

    @Test
    void unNomNeSeDistingueNiParLaCasseNiParLesAccents() {
        assertEquals(CrewNames.key("Éclat d'Or"), CrewNames.key("eclat dor"));
        assertEquals(CrewNames.key("Œuvre"), CrewNames.key("OEUVRE"));
        assertEquals(CrewNames.key("Les Sept"), CrewNames.key("les-sept"));
        assertNotEquals(CrewNames.key("Sept"), CrewNames.key("Huit"));
    }

    @Test
    void lesSosiesEtCaracteresInvisiblesSontRefuses() {
        assertNull(CrewNames.checkName("Gardiens d'Été 2", FORBIDDEN));
        assertEquals("name_chars", CrewNames.checkName("\u0410ube", FORBIDDEN));      // А cyrillique
        assertEquals("name_chars", CrewNames.checkName("Au\u200Bbe", FORBIDDEN));     // espace sans chasse
        assertEquals("name_chars", CrewNames.checkName("<b>Aube</b>", FORBIDDEN));
        assertEquals("name_chars", CrewNames.checkName("Aube\u00a7c", FORBIDDEN));
        assertEquals("name_length", CrewNames.checkName("Au", FORBIDDEN));
        assertEquals("name_length", CrewNames.checkName("A".repeat(25), FORBIDDEN));
        assertEquals("name_forbidden", CrewNames.checkName("Les Âd-mins", FORBIDDEN));
        assertEquals("name_forbidden", CrewNames.checkName("moderateur", FORBIDDEN));
        assertNull(CrewNames.checkTag("SKY", FORBIDDEN));
        assertEquals("tag_length", CrewNames.checkTag("S", FORBIDDEN));
        assertEquals("tag_chars", CrewNames.checkTag("S K", FORBIDDEN));
    }

    @Test
    void lesDroitsDeDepartSuiventLeCahier() {
        Map<CrewRank, Set<CrewRight>> m = CrewRules.defaultRights();
        assertEquals(Set.of(CrewRight.OPEN, CrewRight.DEPOSIT, CrewRight.WAREHOUSE_SEE, CrewRight.WAREHOUSE_DEPOSIT), m.get(CrewRank.RECRUIT));
        assertEquals(Set.of(CrewRight.OPEN, CrewRight.BUILD, CrewRight.DEPOSIT, CrewRight.WAREHOUSE_SEE, CrewRight.WAREHOUSE_DEPOSIT,
                CrewRight.WAREHOUSE_TAKE, CrewRight.WAREHOUSE_CRAFT), m.get(CrewRank.MEMBER));
        assertEquals(Set.of(CrewRight.OPEN, CrewRight.BUILD, CrewRight.DEPOSIT, CrewRight.WITHDRAW, CrewRight.INVITE,
                CrewRight.KICK, CrewRight.DOMAIN, CrewRight.WAREHOUSE_SEE, CrewRight.WAREHOUSE_DEPOSIT, CrewRight.WAREHOUSE_TAKE, CrewRight.WAREHOUSE_CRAFT, CrewRight.WAREHOUSE_MANAGE), m.get(CrewRank.SECOND));
    }

    @Test
    void lePlafondCompteLaJournee() {
        assertTrue(CrewRules.withinCap(1_000, 400, 600));
        assertFalse(CrewRules.withinCap(1_000, 400, 601));
        assertFalse(CrewRules.withinCap(0, 0, 1));
        assertTrue(CrewRules.withinCap(CrewRules.UNLIMITED, Long.MAX_VALUE, Long.MAX_VALUE));
        // un rang au plafond plus bas que ce qui est déjà retiré : plus rien, jamais un reste négatif
        assertEquals(0, CrewRules.remaining(100, 900));
    }

    private static CrewMember member(CrewRank r, long joined) {
        return new CrewMember(UUID.randomUUID(), "x", r, joined);
    }

    @Test
    void leSecondLePlusAncienSuccedeSinonLEquipier() {
        CrewMember captain = member(CrewRank.CAPTAIN, 0), late = member(CrewRank.SECOND, 9), early = member(CrewRank.SECOND, 5),
                mate = member(CrewRank.MEMBER, 1), recruit = member(CrewRank.RECRUIT, 1);
        assertSame(early, CrewRules.successor(List.of(captain, late, mate, early)).orElseThrow());
        assertSame(mate, CrewRules.successor(List.of(captain, mate, recruit)).orElseThrow());
        assertTrue(CrewRules.successor(List.of(captain, recruit)).isEmpty());
        assertSame(mate, CrewRules.successor(List.of(late, mate, early), m -> m == mate).orElseThrow());
    }

    @Test
    void onNeCommandeQueSousSonRang() {
        assertTrue(CrewRules.canSetRank(CrewRank.CAPTAIN, CrewRank.RECRUIT, CrewRank.SECOND));
        assertFalse(CrewRules.canSetRank(CrewRank.CAPTAIN, CrewRank.SECOND, CrewRank.CAPTAIN));
        assertFalse(CrewRules.canSetRank(CrewRank.SECOND, CrewRank.MEMBER, CrewRank.SECOND));
        assertFalse(CrewRules.canSetRank(CrewRank.SECOND, CrewRank.SECOND, CrewRank.RECRUIT));
    }

    @Test
    void unEquipageSurvitALaSauvegarde() {
        Crew c = new Crew(UUID.randomUUID(), "Éclat", "ECL", 42);
        CrewMember boss = member(CrewRank.CAPTAIN, 1), second = member(CrewRank.SECOND, 2);
        second.withdrawDay = 7;
        second.withdrawnCents = 300;
        second.shareLocation = false;
        c.members.put(boss.id(), boss);
        c.members.put(second.id(), second);
        c.rights.get(CrewRank.RECRUIT).add(CrewRight.BUILD);
        c.caps.put(CrewRank.SECOND, 500L);
        c.rankNames.put(CrewRank.RECRUIT, "Mousse");
        c.friendlyFire = true;
        UUID ally = UUID.randomUUID(), guest = UUID.randomUUID();
        c.allies.add(ally);
        c.invites.put(guest, new Crew.Pending("Ana", "Bob", 99));
        c.log(new Crew.LedgerEntry(5, "Bob", "deposit", 100, "bois"));
        c.crest = new Crest("tower", "leaf", 0x123456, 0xF87171);

        Crew r = Crew.load(c.save());
        assertNotNull(r);
        assertEquals(c.save(), r.save());
        assertEquals(300, r.member(second.id()).orElseThrow().withdrawnOn(7));
        assertEquals(0, r.member(second.id()).orElseThrow().withdrawnOn(8));
        assertTrue(r.has(CrewRank.RECRUIT, CrewRight.BUILD) && r.allies().contains(ally) && r.friendlyFire());
        assertEquals("Mousse", r.rankName(CrewRank.RECRUIT));
        assertEquals("Ana", r.invites().get(guest).name());
        assertEquals(c.crest, r.crest());
    }

    /** Avant le 26/12/2026, une couleur était un rang dans la palette. */
    @Test
    void unAncienBlasonGardeSesCouleurs() {
        net.minecraft.nbt.CompoundTag old = new net.minecraft.nbt.CompoundTag();
        old.putString("shape", "tower");
        old.putString("pattern", "leaf");
        old.putInt("primary", 3);
        old.putInt("secondary", 99);
        assertEquals(new Crest("tower", "leaf", Crest.COLORS.get(3), Crest.COLORS.get(0)), Crest.load(old));
    }

    @Test
    void uneCouleurSombreResteLisibleDansLeChat() {
        assertEquals(0xFF7A45, new Crest("circle", "plain", 0xFF7A45, 0).textColor());
        int text = new Crest("circle", "plain", 0x000014, 0).textColor();
        assertTrue((text & 255) > 90 && (text >> 16 & 255) > 80, Integer.toHexString(text));
    }

    @Test
    void uneSauvegardeSansCapitaineEnRetrouveUn() {
        Crew c = new Crew(UUID.randomUUID(), "Aube", "AU", 0);
        CrewMember mate = member(CrewRank.MEMBER, 1);
        c.members.put(mate.id(), mate);
        assertEquals(mate.id(), Crew.load(c.save()).captain().id());
        assertNull(Crew.load(new Crew(UUID.randomUUID(), "Vide", "VI", 0).save()));
    }

    @Test
    void leContratGranditAvecLesMembresActifs() {
        assertEquals(1.0, CrewContractMath.factor(1, 0.75));
        assertEquals(1.0, CrewContractMath.factor(0, 0.75));
        assertEquals(4.0, CrewContractMath.factor(5, 0.75));
        assertEquals(CrewContractMath.factor(12, 0.75), CrewContractMath.factor(80, 0.75));
        assertEquals(5, CrewContractMath.minimum(100, 0.05));
        assertEquals(1, CrewContractMath.minimum(3, 0));
    }
}
