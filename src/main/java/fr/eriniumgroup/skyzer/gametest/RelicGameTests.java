package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.relic.RelicConfig;
import fr.eriniumgroup.skyzer.relic.RelicContent;
import fr.eriniumgroup.skyzer.relic.RelicEffects;
import fr.eriniumgroup.skyzer.relic.RelicItem;
import fr.eriniumgroup.skyzer.relic.RelicType;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;

/** Emplacements et effets des reliques (M15). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RelicGameTests {

    private RelicGameTests() {}

    private static ServerPlayer player(GameTestHelper h, String name) {
        ServerPlayer p = TestPlayers.join(h, name);
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }

    private static void equip(ServerPlayer p, int slot, RelicType type) {
        CuriosApi.getCuriosInventory(p).resolve().orElseThrow().getStacksHandler("relic").orElseThrow().getStacks()
                .setStackInSlot(slot, type == null ? ItemStack.EMPTY : new ItemStack(RelicContent.item(type)));
    }

    @GameTest(template = "empty3x3x3", batch = "m15Emplacement")
    public static void emplacementRelicPresent(GameTestHelper h) {
        ServerPlayer p = player(h, "m15Slots");
        int size = CuriosApi.getCuriosInventory(p).resolve().orElseThrow().getStacksHandler("relic")
                .map(s -> s.getSlots()).orElse(0);
        TestPlayers.leave(p);
        h.assertTrue(size == 3, "emplacements de relique : " + size);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m15Double")
    public static void memeReliqueRefuseeDeuxFois(GameTestHelper h) {
        ServerPlayer p = player(h, "m15Double");
        equip(p, 0, RelicType.SAP_TALISMAN);
        ItemStack stack = new ItemStack(RelicContent.item(RelicType.SAP_TALISMAN));
        RelicItem item = (RelicItem) stack.getItem();
        boolean second = item.canEquip(new SlotContext("relic", p, 1, false, true), stack);
        boolean same = item.canEquip(new SlotContext("relic", p, 0, false, true), stack);
        equip(p, 0, null);
        TestPlayers.leave(p);
        h.assertTrue(!second, "deuxième exemplaire accepté");
        h.assertTrue(same, "relique refusée à sa propre case");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m15Desactivee")
    public static void reliqueDesactiveeSansEffet(GameTestHelper h) {
        ServerPlayer p = player(h, "m15Couronne");
        equip(p, 0, RelicType.ECHO_CROWN);
        RelicEffects.refresh(p);
        float with = p.getMaxHealth();
        RelicConfig.toggle(RelicType.ECHO_CROWN).set(false);
        RelicEffects.refresh(p);
        float without = p.getMaxHealth();
        boolean active = RelicItem.active(p, RelicType.ECHO_CROWN);
        RelicConfig.toggle(RelicType.ECHO_CROWN).set(true);
        equip(p, 0, null);
        RelicEffects.refresh(p);
        TestPlayers.leave(p);
        h.assertTrue(with == 24, "vie avec la couronne : " + with);
        h.assertTrue(without == 20 && !active, "couronne désactivée encore active : " + without);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m15Chute")
    public static void astrolabeDivisePourDeux(GameTestHelper h) {
        ServerPlayer p = player(h, "m15Astrolabe");
        equip(p, 0, RelicType.BROKEN_ASTROLABE);
        float[] fall = ForgeHooks.onLivingFall(p, 10, 1);
        equip(p, 0, null);
        TestPlayers.leave(p);
        h.assertTrue(fall != null && Math.abs(fall[1] - 0.5f) < 1e-4, "multiplicateur de chute : "
                + (fall == null ? "annulée" : fall[1]));
        h.succeed();
    }
}
