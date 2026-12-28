package fr.eriniumgroup.skyzer.actionlog.lookup;

import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import fr.eriniumgroup.skyzer.actionlog.ActionType;
import fr.eriniumgroup.skyzer.actionlog.store.StoreQuery;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LookupQueryTest {

    static final long J3 = 3 * 86_400_000L;

    private static String erreur(String args) {
        return LookupQuery.parse(args, J3, 100).errorKey();
    }

    @Test void complet() {
        LookupQuery q = LookupQuery.parse("u:Steve r:10 t:2h a:container", J3, 100).query();
        assertEquals("Steve", q.player());
        assertEquals(10, q.radius());
        assertEquals(7_200_000L, q.sinceMillis());
        assertEquals(EnumSet.of(ActionType.CONTAINER_OPEN, ActionType.ITEM_TAKE, ActionType.ITEM_PUT), q.actions());
    }

    @Test void tempsParDefaut() {
        assertEquals(J3, LookupQuery.parse("u:Steve", J3, 100).query().sinceMillis());
    }

    @Test void erreurs() {
        assertEquals("skyzer_beyond.actionlog.lookup.radius_too_large", erreur("r:500"));
        assertEquals("skyzer_beyond.actionlog.lookup.bad_radius", erreur("r:-1"));
        assertEquals("skyzer_beyond.actionlog.lookup.need_filter", erreur("t:1d"));
        assertEquals("skyzer_beyond.actionlog.lookup.bad_token", erreur("x:1"));
        assertEquals("skyzer_beyond.actionlog.lookup.bad_token", erreur("Steve"));
        assertEquals("skyzer_beyond.actionlog.lookup.bad_action", erreur("a:voler"));
        assertEquals("skyzer_beyond.actionlog.lookup.bad_time", erreur("u:A t:0s"));
    }

    @Test void parObjet() {
        StoreQuery q = LookupQuery.parse("i:Diamond", J3, 100).query().toStoreQuery(null, null, 1_000_000_000L);
        assertTrue(q.filter().test(new ActionRecord(1, ActionType.ITEM_DROP, 0, 64, 0, null, "Steve", "minecraft:diamond", 1, "")));
        assertFalse(q.filter().test(new ActionRecord(1, ActionType.ITEM_DROP, 0, 64, 0, null, "Steve", "minecraft:dirt", 1, "")));
        assertFalse(q.filter().test(new ActionRecord(1, ActionType.STAFF_COMMAND, 0, 64, 0, null, "Steve", "give diamond", 1, "")));
    }

    @Test void filtre() {
        StoreQuery q = LookupQuery.parse("u:steve r:5 a:break", J3, 100).query()
                .toStoreQuery("minecraft:overworld", new BlockPos(0, 64, 0), 1_000_000_000L);
        ActionRecord proche = new ActionRecord(1, ActionType.BLOCK_BREAK, 5, 64, -5, null, "Steve", "b", 1, "");
        assertTrue(q.filter().test(proche));
        assertFalse(q.filter().test(new ActionRecord(1, ActionType.BLOCK_BREAK, 6, 64, 0, null, "Steve", "b", 1, "")));
        assertFalse(q.filter().test(new ActionRecord(1, ActionType.BLOCK_PLACE, 0, 64, 0, null, "Steve", "b", 1, "")));
        assertFalse(q.filter().test(new ActionRecord(1, ActionType.BLOCK_BREAK, 0, 64, 0, null, "Alex", "b", 1, "")));
        assertEquals(4, q.regions().size());
    }
}
