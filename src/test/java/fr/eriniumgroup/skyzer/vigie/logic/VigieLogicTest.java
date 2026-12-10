package fr.eriniumgroup.skyzer.vigie.logic;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.ToLongFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VigieLogicTest {

    private static final WatchedItem FER = new WatchedItem(new ResourceLocation("minecraft", "iron_ingot"), Optional.empty(), false);
    private static final WatchedItem OR = new WatchedItem(new ResourceLocation("minecraft", "gold_ingot"), Optional.empty(), false);

    private static VigieSettings ferEtOr(Combinator c) {
        return new VigieSettings(List.of(new Condition(FER, Comparison.GT, 1000), new Condition(OR, Comparison.LT, 64)),
                c, OutputMode.BINARY, Optional.empty(), 0, 1000, 20);
    }

    private static ToLongFunction<WatchedItem> stock(long fer, long or) {
        return w -> w.equals(FER) ? fer : w.equals(OR) ? or : 0;
    }

    private static VigieSettings analog(List<Condition> conditions, long min, long max) {
        return new VigieSettings(conditions, Combinator.AND, OutputMode.ANALOG, Optional.of(FER), min, max, 20);
    }

    @Test
    void ferPlusDeMilleEtOrMoinsDe64() {
        assertEquals(15, VigieLogic.signal(ferEtOr(Combinator.AND), stock(1500, 10)));
        assertEquals(0, VigieLogic.signal(ferEtOr(Combinator.AND), stock(1000, 10)));
        assertEquals(0, VigieLogic.signal(ferEtOr(Combinator.AND), stock(1500, 64)));
    }

    @Test
    void combinaisonOu() {
        assertEquals(15, VigieLogic.signal(ferEtOr(Combinator.OR), stock(900, 10)));
        assertEquals(0, VigieLogic.signal(ferEtOr(Combinator.OR), stock(900, 100)));
    }

    @Test
    void operateursAuxBornes() {
        assertTrue(Comparison.LT.test(63, 64));
        assertFalse(Comparison.LT.test(64, 64));
        assertTrue(Comparison.LE.test(64, 64));
        assertFalse(Comparison.LE.test(65, 64));
        assertTrue(Comparison.EQ.test(64, 64));
        assertFalse(Comparison.EQ.test(63, 64));
        assertTrue(Comparison.GE.test(64, 64));
        assertFalse(Comparison.GE.test(63, 64));
        assertTrue(Comparison.GT.test(65, 64));
        assertFalse(Comparison.GT.test(64, 64));
    }

    @Test
    void listeVideNEmetRien() {
        assertEquals(0, VigieLogic.signal(VigieSettings.defaults(), stock(5, 5)));
    }

    @Test
    void analogiqueProportionnel() {
        assertEquals(0, VigieLogic.analog(0, 0, 1000));
        assertEquals(7, VigieLogic.analog(500, 0, 1000));
        assertEquals(14, VigieLogic.analog(999, 0, 1000));
        assertEquals(15, VigieLogic.analog(1000, 0, 1000));
        assertEquals(15, VigieLogic.analog(5000, 0, 1000));
        assertEquals(7, VigieLogic.analog(150, 100, 200));
        assertEquals(0, VigieLogic.analog(50, 100, 200));
    }

    @Test
    void analogiqueConditionne() {
        VigieSettings s = analog(List.of(new Condition(OR, Comparison.LT, 64)), 0, 1000);
        assertEquals(7, VigieLogic.signal(s, stock(500, 10)));
        assertEquals(0, VigieLogic.signal(s, stock(500, 100)));
        assertEquals(7, VigieLogic.signal(analog(List.of(), 0, 1000), stock(500, 100)));
    }

    @Test
    void analogiqueSansDebordement() {
        assertEquals(15, VigieLogic.analog(Long.MAX_VALUE, 0, Long.MAX_VALUE - 1));
        assertEquals(7, VigieLogic.analog(Long.MAX_VALUE / 2, 0, Long.MAX_VALUE));
    }

    @Test
    void formatCompact() {
        assertEquals("999", QuantityFormat.compact(999));
        assertEquals("1.5k", QuantityFormat.compact(1500));
        assertEquals("12.3k", QuantityFormat.compact(12_345));
        assertEquals("999.9k", QuantityFormat.compact(999_999));
        assertEquals("1M", QuantityFormat.compact(1_000_000));
        assertEquals("2.5G", QuantityFormat.compact(2_500_000_000L));
        assertEquals("9.2E", QuantityFormat.compact(Long.MAX_VALUE));
    }

    @Test
    void validation() {
        assertEquals(Optional.empty(), ferEtOr(Combinator.AND).validate(8, 5));
        List<Condition> nine = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            nine.add(new Condition(FER, Comparison.GT, i));
        }
        assertError("too_many", new VigieSettings(nine, Combinator.AND, OutputMode.BINARY, Optional.empty(), 0, 1, 20));
        assertError("empty", VigieSettings.defaults());
        assertEquals(Optional.empty(), analog(List.of(), 0, 10).validate(8, 5));
        assertError("bounds", analog(List.of(), 10, 10));
        assertError("negative", analog(List.of(new Condition(FER, Comparison.GT, -1)), 0, 10));
        assertError("interval", ferEtOr(Combinator.AND).withInterval(2));
        assertError("interval", ferEtOr(Combinator.AND).withInterval(1201));
        assertError("analog_item", new VigieSettings(List.of(), Combinator.AND, OutputMode.ANALOG, Optional.empty(), 0, 1, 20));
        CompoundTag huge = new CompoundTag();
        huge.putString("a", "x".repeat(WatchedItem.MAX_NBT_CHARS));
        WatchedItem big = new WatchedItem(FER.item(), Optional.of(huge), true);
        assertError("nbt_too_big", analog(List.of(new Condition(big, Comparison.GT, 1)), 0, 10));
        assertFalse(analog(List.of(new Condition(big, Comparison.GT, 1)), 0, 10).withinHardLimits());
        assertTrue(VigieSettings.defaults().withinHardLimits());
    }

    private static void assertError(String name, VigieSettings s) {
        assertEquals(Optional.of("skyzer_beyond.vigie.ui.error." + name), s.validate(8, 5));
    }

    @Test
    void codecAllerRetour() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Damage", 3);
        WatchedItem strict = new WatchedItem(new ResourceLocation("iron_sword"), Optional.of(tag), true);
        VigieSettings s = new VigieSettings(List.of(new Condition(strict, Comparison.GE, 5_000_000_000L)), Combinator.OR,
                OutputMode.ANALOG, Optional.of(FER), 1, 2, 40);
        var json = VigieSettings.CODEC.encodeStart(JsonOps.INSTANCE, s).result().orElseThrow();
        assertEquals(s, VigieSettings.CODEC.parse(JsonOps.INSTANCE, json).result().orElseThrow());
        assertEquals("ge", json.getAsJsonObject().getAsJsonArray("conditions").get(0).getAsJsonObject().get("op").getAsString());
    }

    @Test
    void codecRefuseLesDonneesForgees() {
        var json = VigieSettings.CODEC.encodeStart(JsonOps.INSTANCE, ferEtOr(Combinator.AND)).result().orElseThrow();
        JsonObject condition = json.getAsJsonObject().getAsJsonArray("conditions").get(0).getAsJsonObject();
        condition.getAsJsonObject("item").addProperty("nbt", "{a:".repeat(500));
        assertTrue(VigieSettings.CODEC.parse(JsonOps.INSTANCE, json).result().isEmpty(), "NBT trop long");
        condition.getAsJsonObject("item").addProperty("nbt", "{illisible");
        assertTrue(VigieSettings.CODEC.parse(JsonOps.INSTANCE, json).result().isEmpty(), "NBT illisible");
        condition.getAsJsonObject("item").remove("nbt");
        condition.addProperty("op", "!=");
        assertTrue(VigieSettings.CODEC.parse(JsonOps.INSTANCE, json).result().isEmpty(), "opérateur inconnu");
    }

    @Test
    void rechercheSansAccentsNiCasse() {
        assertEquals("epee en fer", SearchText.normalize("  Épée en Fer "));
        assertTrue(SearchText.normalize("Lingot de fer").contains(SearchText.normalize("LINGOT")));
    }
}
