package fr.eriniumgroup.skyzer.gametest;

import com.mojang.authlib.GameProfile;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.protection.DismantlePacket;
import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.protection.Ownership;
import fr.eriniumgroup.skyzer.protection.ProtectionContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Bloc d'essai posé en (1,2,1), propriétaire fixé par {@code setOwner}. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ProtectionGameTests {

    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private ProtectionGameTests() {}

    private static OwnedBlockEntity place(GameTestHelper h, ServerPlayer owner) {
        h.setBlock(AT, ProtectionContent.TEST_PROTECTED.get());
        OwnedBlockEntity be = (OwnedBlockEntity) h.getBlockEntity(AT);
        be.setOwner(owner);
        return be;
    }

    private static void need(GameTestHelper h, boolean cond, String msg) {
        if (!cond) {
            h.fail(msg);
        }
    }

    private static List<ItemEntity> drops(GameTestHelper h) {
        BlockPos abs = h.absolutePos(AT);
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(3));
    }

    @GameTest(template = "empty3x3x3")
    public static void explosionNeCassePasUnBlocProtege(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "ProtExplo");
        place(h, o);
        h.setBlock(new BlockPos(2, 2, 1), Blocks.DIRT);
        BlockPos c = h.absolutePos(new BlockPos(1, 3, 1));
        h.getLevel().explode(null, c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5, 4f, Level.ExplosionInteraction.TNT);
        need(h, h.getBlockState(AT).is(ProtectionContent.TEST_PROTECTED.get()), "bloc protégé détruit");
        need(h, h.getBlockState(new BlockPos(2, 2, 1)).isAir(), "bloc témoin intact : l explosion n a rien détruit");
        TestPlayers.leave(o);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void lePistonNeLePoussePas(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "ProtPiston");
        place(h, o);
        h.setBlock(new BlockPos(0, 2, 1), Blocks.STICKY_PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
        h.setBlock(new BlockPos(-1, 2, 1), Blocks.REDSTONE_BLOCK);
        h.runAfterDelay(10, () -> {
            need(h, h.getBlockState(AT).is(ProtectionContent.TEST_PROTECTED.get()), "bloc poussé");
            TestPlayers.leave(o);
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3")
    public static void demontageParLeProprietaire(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "ProtProprio");
        place(h, o);
        DismantlePacket.handle(new DismantlePacket(h.absolutePos(AT)), o);
        need(h, h.getBlockState(AT).isAir(), "bloc toujours là");
        List<ItemEntity> d = drops(h);
        need(h, d.size() == 1 && d.get(0).getItem().is(ProtectionContent.TEST_PROTECTED_ITEM.get()), "objet non rendu");
        String tag = d.get(0).getItem().getTag() == null ? "" : d.get(0).getItem().getTag().toString();
        need(h, tag.contains("OwnerName"), "propriétaire absent de BlockEntityTag : " + tag);
        TestPlayers.leave(o);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void demontageRefuseAUnAutreJoueur(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "ProtProprio2");
        ServerPlayer other = TestPlayers.join(h, "ProtAutre");
        place(h, o);
        DismantlePacket.handle(new DismantlePacket(h.absolutePos(AT)), other);
        need(h, h.getBlockState(AT).is(ProtectionContent.TEST_PROTECTED.get()), "bloc démonté par un autre");
        need(h, drops(h).isEmpty(), "objet apparu");
        TestPlayers.leave(o);
        TestPlayers.leave(other);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void fauxJoueurDuProprietaireRefuse(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "ProtProprio3");
        OwnedBlockEntity be = place(h, o);
        var fake = FakePlayerFactory.get(h.getLevel(), new GameProfile(o.getUUID(), "ProtProprio3"));
        need(h, !Ownership.canManage(fake, be), "faux joueur accepté");
        need(h, Ownership.canManage(o, be), "propriétaire refusé");
        TestPlayers.leave(o);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void demontageHorsDePorteeRefuse(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "ProtLoin");
        place(h, o);
        BlockPos abs = h.absolutePos(AT);
        o.teleportTo(h.getLevel(), abs.getX() + 20.5, abs.getY(), abs.getZ() + 0.5, 0, 0);
        DismantlePacket.handle(new DismantlePacket(abs), o);
        need(h, h.getBlockState(AT).is(ProtectionContent.TEST_PROTECTED.get()), "démonté à 20 blocs");
        TestPlayers.leave(o);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void leStaffDemonteLeBlocDUnAutre(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "ProtProprio4");
        ServerPlayer staff = TestPlayers.join(h, "ProtStaff");
        OwnedBlockEntity be = place(h, o);
        TestPlayers.op(staff);
        need(h, Ownership.canManage(staff, be), "staff refusé");
        DismantlePacket.handle(new DismantlePacket(h.absolutePos(AT)), staff);
        need(h, h.getBlockState(AT).isAir(), "bloc toujours là");
        TestPlayers.leave(o);
        TestPlayers.leave(staff);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void cassageNormalAnnule(GameTestHelper h) {
        ServerPlayer o = TestPlayers.join(h, "ProtProprio5");
        ServerPlayer other = TestPlayers.join(h, "ProtCasseur");
        place(h, o);
        boolean broke = other.gameMode.destroyBlock(h.absolutePos(AT));
        need(h, !broke, "destroyBlock a réussi");
        need(h, h.getBlockState(AT).is(ProtectionContent.TEST_PROTECTED.get()), "bloc cassé");
        TestPlayers.leave(o);
        TestPlayers.leave(other);
        h.succeed();
    }

    @SuppressWarnings("unused")
    private static ItemStack unused() { return ItemStack.EMPTY; }
}
