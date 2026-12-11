package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.world.WorldFlags;
import fr.eriniumgroup.skyzer.world.fauna.BrassBeetle;
import fr.eriniumgroup.skyzer.world.fauna.FaunaContent;
import fr.eriniumgroup.skyzer.world.fauna.FaunaSetup;
import fr.eriniumgroup.skyzer.world.fauna.SapGrazer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Faune (M14). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FaunaGameTests {

    private FaunaGameTests() {}

    @GameTest(template = "empty3x3x3", batch = "m14Interrupteur")
    public static void activeParDefautCoupeeAucuneApparition(GameTestHelper h) {
        h.assertTrue(WorldFlags.ENABLE_FAUNA.get(), "la faune doit être active par défaut");
        boolean allowed;
        WorldFlags.ENABLE_FAUNA.set(false);
        try {
            allowed = FaunaSetup.allowed("sap_grazer", h.getLevel().getRandom());
        } finally {
            WorldFlags.ENABLE_FAUNA.set(true);
        }
        h.assertTrue(!allowed, "apparition permise à interrupteur coupé");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m14Tonte")
    public static void tondreLeBrouteurNeDonneQuUneFois(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "m14Tonte");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
        SapGrazer grazer = h.spawn(FaunaContent.SAP_GRAZER.get(), new BlockPos(1, 2, 1));
        p.interactOn(grazer, InteractionHand.MAIN_HAND);
        p.interactOn(grazer, InteractionHand.MAIN_HAND);
        int moss = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(new BlockPos(1, 2, 1))).inflate(6),
                i -> i.getItem().is(FaunaContent.SEVE_MOSS.get())).stream().mapToInt(i -> i.getItem().getCount()).sum()
                + p.getInventory().countItem(FaunaContent.SEVE_MOSS.get());
        boolean sheared = grazer.isSheared();
        grazer.discard();
        TestPlayers.leave(p);
        h.assertTrue(sheared && moss >= 1 && moss <= 3, "tonte : " + moss);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m14Mue", timeoutTicks = 100)
    public static void leScarabeAdulteMueUneFoisPuisAttend(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        BrassBeetle beetle = h.spawn(FaunaContent.BRASS_BEETLE.get(), at);
        beetle.setNoAi(true);
        CompoundTag tag = beetle.saveWithoutId(new CompoundTag());
        tag.putInt("Shed", 5);
        beetle.load(tag);
        h.runAfterDelay(40, () -> {
            int chitin = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(at)).inflate(6),
                    i -> i.getItem().is(FaunaContent.BRASS_CHITIN.get())).stream().mapToInt(i -> i.getItem().getCount()).sum();
            beetle.discard();
            h.assertTrue(chitin == 1, "une mue attendue : " + chitin);
            h.succeed();
        });
    }
}
