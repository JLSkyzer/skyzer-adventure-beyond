package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.world.companion.Gleaner;
import fr.eriniumgroup.skyzer.world.fauna.FaunaContent;
import fr.eriniumgroup.skyzer.world.mount.SkyGlider;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Monture et compagnon (M14). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MountGameTests {

    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private MountGameTests() {}

    private static ServerPlayer survivor(GameTestHelper h, String name) {
        ServerPlayer p = TestPlayers.join(h, name);
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        return p;
    }

    private static int dropped(GameTestHelper h, net.minecraft.world.item.Item item) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(AT)).inflate(8),
                i -> i.getItem().is(item)).stream().mapToInt(i -> i.getItem().getCount()).sum();
    }

    @GameTest(template = "empty3x3x3", batch = "m14Harnais", timeoutTicks = 100)
    public static void unAutreNeMonteNiNeSelleEtLaMortRendUnSeulHarnais(GameTestHelper h) {
        ServerPlayer owner = survivor(h, "m14Maitre");
        ServerPlayer other = survivor(h, "m14Autre");
        SkyGlider glider = h.spawn(FaunaContent.SKY_GLIDER.get(), AT);
        glider.tame(owner);
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(FaunaContent.GLIDER_HARNESS.get()));
        owner.interactOn(glider, InteractionHand.MAIN_HAND);
        boolean saddled = glider.isSaddled() && owner.getMainHandItem().isEmpty();
        other.interactOn(glider, InteractionHand.MAIN_HAND);
        boolean refused = !other.isPassenger();
        glider.kill();
        h.runAfterDelay(30, () -> {
            int harness = dropped(h, FaunaContent.GLIDER_HARNESS.get());
            TestPlayers.leave(owner);
            TestPlayers.leave(other);
            h.assertTrue(saddled, "harnais non posé ou non consommé");
            h.assertTrue(refused, "un autre joueur a pu monter");
            h.assertTrue(harness == 1, "harnais rendus : " + harness);
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m14Battements")
    public static void laSauvegardeGardeLeProprietaireLeHarnaisEtLesBattements(GameTestHelper h) {
        ServerPlayer owner = survivor(h, "m14Sauvegarde");
        SkyGlider glider = h.spawn(FaunaContent.SKY_GLIDER.get(), AT);
        glider.tame(owner);
        glider.equipSaddle(null);
        glider.handleStartJump(100);
        CompoundTag tag = glider.saveWithoutId(new CompoundTag());
        int flaps = glider.flaps();
        glider.discard();
        SkyGlider again = FaunaContent.SKY_GLIDER.get().create(h.getLevel());
        again.load(tag);
        TestPlayers.leave(owner);
        h.assertTrue(again.isSaddled() && owner.getUUID().equals(again.getOwnerUUID()), "monture perdue");
        h.assertTrue(again.flaps() == flaps, "les battements reviennent à la reconnexion");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m14Glaneur", timeoutTicks = 300)
    public static void leGlaneurApporteSansDupliquer(GameTestHelper h) {
        ServerPlayer owner = survivor(h, "m14Glaneur");
        Gleaner gleaner = h.spawn(FaunaContent.GLEANER.get(), AT);
        gleaner.tame(owner);
        ItemEntity item = new ItemEntity(h.getLevel(), gleaner.getX(), gleaner.getY(), gleaner.getZ(),
                new ItemStack(Items.DIAMOND, 3));
        item.setNoPickUpDelay();
        item.setDeltaMovement(0, 0, 0);
        h.getLevel().addFreshEntity(item);
        h.runAfterDelay(200, () -> {
            int total = owner.getInventory().countItem(Items.DIAMOND) + dropped(h, Items.DIAMOND);
            gleaner.discard();
            TestPlayers.leave(owner);
            h.assertTrue(total == 3, "diamants : " + total);
            h.succeed();
        });
    }
}
