package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.shop.ShopContent;
import fr.eriniumgroup.skyzer.shop.ShopService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Bloc Comptoir : incassable, réservé au staff, registre des Comptoirs (M4, tâche 4). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ComptoirGameTests {

    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private ComptoirGameTests() {}

    private static void need(GameTestHelper h, boolean cond, String msg) {
        if (!cond) {
            h.fail(msg);
        }
    }

    /** Un test qui écrit au-delà de son modèle (TNT) reçoit son propre lot : exécution séquentielle (leçon du dépôt). */
    @GameTest(template = "empty3x3x3", timeoutTicks = 140, batch = "shop_comptoir_tnt")
    public static void leComptoirResisteALaTnt(GameTestHelper h) {
        h.setBlock(AT, ShopContent.COMPTOIR.get().defaultBlockState());
        h.setBlock(new BlockPos(2, 2, 1), Blocks.DIRT);
        BlockPos c = h.absolutePos(new BlockPos(1, 3, 1));
        h.getLevel().explode(null, c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5, 8f, Level.ExplosionInteraction.TNT);
        need(h, h.getBlockState(AT).is(ShopContent.COMPTOIR.get()), "Comptoir détruit par l'explosion");
        need(h, h.getBlockState(new BlockPos(2, 2, 1)).isAir(), "bloc témoin intact : l'explosion n'a rien détruit, test sans valeur");
        PrimedTnt tnt = new PrimedTnt(h.getLevel(), c.getX() + 0.5, c.getY(), c.getZ() + 0.5, null);
        tnt.setFuse(20);
        h.getLevel().addFreshEntity(tnt);
        h.runAfterDelay(60, () -> {
            need(h, h.getBlockState(AT).is(ShopContent.COMPTOIR.get()), "Comptoir détruit par la TNT amorcée");
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "comptoir_lecomptoirestincassable")
    public static void leComptoirEstIncassable(GameTestHelper h) {
        h.setBlock(AT, ShopContent.COMPTOIR.get().defaultBlockState());
        BlockPos abs = h.absolutePos(AT);
        float speed = h.getBlockState(AT).getDestroySpeed(h.getLevel(), abs);
        need(h, speed == -1f, "dureté attendue -1, lue " + speed);
        var fake = FakePlayerFactory.getMinecraft(h.getLevel());
        fake.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() - 1.5);
        boolean casse = fake.gameMode.destroyBlock(abs);
        need(h, !casse && h.getBlockState(AT).is(ShopContent.COMPTOIR.get()), "un faux joueur (déployeur, foreuse…) a cassé le Comptoir");
        ServerPlayer p = TestPlayers.join(h, "CptCasse" + Integer.toString(new java.util.Random().nextInt(100000), 36));
        p.teleportTo(h.getLevel(), abs.getX() + 0.5, abs.getY(), abs.getZ() - 1.5, 0, 0);
        boolean casseJoueur = p.gameMode.destroyBlock(abs);
        TestPlayers.leave(p);
        need(h, !casseJoueur && h.getBlockState(AT).is(ShopContent.COMPTOIR.get()), "un joueur non staff a cassé le Comptoir");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "comptoir_unjoueurnonstaffnepeutpasposer")
    public static void unJoueurNonStaffNePeutPasPoser(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "CptPose" + Integer.toString(new java.util.Random().nextInt(100000), 36));
        BlockPos sol = new BlockPos(1, 1, 1);
        h.setBlock(sol, Blocks.STONE);
        BlockPos absSol = h.absolutePos(sol);
        BlockPos cible = h.absolutePos(AT);
        p.teleportTo(h.getLevel(), absSol.getX() + 0.5, absSol.getY() + 2, absSol.getZ() - 1.5, 0, 0);
        ItemStack stack = new ItemStack(ShopContent.COMPTOIR_ITEM.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(absSol), Direction.UP, absSol, false);
        p.gameMode.useItemOn(p, h.getLevel(), stack, InteractionHand.MAIN_HAND, hit);
        need(h, h.getLevel().getBlockState(cible).isAir(), "un joueur non staff a posé un Comptoir : " + h.getLevel().getBlockState(cible));
        // Témoin : le même geste par un staff pose bien le bloc (sans quoi le refus ci-dessus ne prouverait rien).
        TestPlayers.op(p);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ShopContent.COMPTOIR_ITEM.get()));
        p.gameMode.useItemOn(p, h.getLevel(), p.getItemInHand(InteractionHand.MAIN_HAND), InteractionHand.MAIN_HAND, hit);
        boolean pose = h.getLevel().getBlockState(cible).is(ShopContent.COMPTOIR.get());
        TestPlayers.leave(p);
        need(h, pose, "un staff n'a pas pu poser le Comptoir : " + h.getLevel().getBlockState(cible));
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "comptoir_deuxcomptoirspartagentlecatalogueetsonte")
    public static void deuxComptoirsPartagentLeCatalogueEtSontEnregistres(GameTestHelper h) {
        BlockPos a = new BlockPos(0, 1, 0), b = new BlockPos(2, 1, 2);
        h.setBlock(a, ShopContent.COMPTOIR.get().defaultBlockState());
        h.setBlock(b, ShopContent.COMPTOIR.get().defaultBlockState());
        ShopService s = ShopService.get(h.getLevel().getServer());
        GlobalPos ga = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(a));
        GlobalPos gb = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(b));
        need(h, s.comptoirs().contains(ga) && s.comptoirs().contains(gb), "les deux Comptoirs doivent être enregistrés");
        h.setBlock(a, Blocks.AIR);
        need(h, !s.comptoirs().contains(ga) && s.comptoirs().contains(gb), "retirer un Comptoir ne retire que lui du registre");
        h.setBlock(b, Blocks.AIR);
        need(h, !s.comptoirs().contains(gb), "le second Comptoir doit disparaître du registre");
        h.succeed();
    }
}
