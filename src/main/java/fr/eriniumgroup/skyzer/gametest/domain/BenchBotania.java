package fr.eriniumgroup.skyzer.gametest.domain;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import vazkii.botania.api.block_entity.FunctionalFlowerBlockEntity;
import vazkii.botania.common.block.BotaniaFlowerBlocks;
import vazkii.botania.common.entity.BotaniaEntities;
import vazkii.botania.common.entity.ManaBurstEntity;
import vazkii.botania.common.item.BotaniaItems;
import vazkii.botania.common.item.HornItem;
import vazkii.botania.common.item.ManaTabletItem;
import vazkii.botania.common.item.rod.ShiftingCrustRodItem;
import vazkii.botania.common.item.rod.TerraFirmaRodItem;

import java.lang.reflect.Method;
import java.util.List;

/** Cas de Botania (E5.3). */
final class BenchBotania {

    private BenchBotania() {}

    /** L'acteur a de la mana à volonté, et ce bâton en main. */
    private static ItemStack rod(BenchSite s, net.minecraft.world.item.Item item) {
        ItemStack tablet = new ItemStack(BotaniaItems.manaTablet);
        ManaTabletItem.setStackCreative(tablet);
        s.actor.getInventory().setItem(8, tablet);
        ItemStack rod = new ItemStack(item);
        s.hold(rod);
        s.stand(-2, 1, 0);
        return rod;
    }

    private static void burst(BenchSite s, net.minecraft.world.item.Item lens) {
        int x = s.from(-6);
        BlockPos o = s.at(x, 0, 0);
        ManaBurstEntity b = new ManaBurstEntity(BotaniaEntities.MANA_BURST, s.level);
        b.setPos(o.getX() + .5, o.getY() + .5, o.getZ() + .5);
        b.setMana(400);
        b.setStartingMana(400);
        b.setMinManaLoss(100);
        b.setManaLossPerTick(1);
        b.setSourceLens(new ItemStack(lens));
        b.setBurstSourceCoords(o);
        b.setDeltaMovement(s.stranger ? -.5 : .5, 0, 0);
        s.level.addFreshEntity(b);
    }

    private static boolean floor(BenchSite s, java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState> changed) {
        for (int x = -12; x <= 0; x++) { // tout le sol posé : une fleur tire sa cible au hasard dans son rayon
            for (int z = -5; z <= 5; z++) {
                if (changed.test(s.get(x, -1, z))) {
                    return true;
                }
            }
        }
        return false;
    }

    static List<BenchCase> cases() {
        return List.of(
                BenchCase.later("Botania : lentille de perçage", 60, s -> s.set(-3, 0, 0, Blocks.DIRT), s -> burst(s, BotaniaItems.lensMine), s -> !s.is(-3, 0, 0, Blocks.DIRT)),
                BenchCase.later("Botania : lentille de feu", 60, s -> s.set(-3, 0, 0, Blocks.NETHERRACK), s -> burst(s, BotaniaItems.lensFire),
                        s -> s.is(-2, 0, 0, Blocks.FIRE) || s.is(-4, 0, 0, Blocks.FIRE)),
                BenchCase.now("Botania : bâton de permutation", s -> s.set(-3, 0, 0, Blocks.DIRT), s -> {
                    ItemStack rod = rod(s, BotaniaItems.exchangeRod);
                    s.actor.getInventory().setItem(7, new ItemStack(Items.COBBLESTONE, 64));
                    ((ShiftingCrustRodItem) rod.getItem()).exchange(s.level, s.actor, s.at(-3, 0, 0), rod, Items.COBBLESTONE);
                }, s -> !s.is(-3, 0, 0, Blocks.DIRT)),
                BenchCase.now("Botania : bâton de terraformation", s -> {
                    for (int x = -5; x <= -1; x++) {
                        for (int y = 0; y < 3; y++) {
                            s.set(x, y, 0, Blocks.DIRT);
                        }
                    }
                }, s -> {
                    ItemStack rod = rod(s, BotaniaItems.terraformRod);
                    try {
                        Method m = TerraFirmaRodItem.class.getDeclaredMethod("terraform", ItemStack.class, Level.class, net.minecraft.world.entity.player.Player.class);
                        m.setAccessible(true);
                        m.invoke(rod.getItem(), rod, s.level, s.actor);
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException(e);
                    }
                }, s -> !s.is(-3, 2, 0, Blocks.DIRT)),
                BenchCase.now("Botania : cor de la nature", s -> {
                    for (int x = -5; x <= -1; x++) {
                        s.set(x, -1, 0, Blocks.GRASS_BLOCK);
                        s.set(x, 0, 0, Blocks.GRASS);
                    }
                }, s -> {
                    s.stand(1, 0, 0);
                    HornItem.breakGrass(s.level, new ItemStack(BotaniaItems.grassHorn), s.at(1, 0, 0), s.actor);
                }, s -> !s.is(-3, 0, 0, Blocks.GRASS)),
                BenchCase.later("Botania : Hopperhock", 120, s -> {
                    int x = s.from(-1);
                    s.set(x, -1, 0, Blocks.GRASS_BLOCK);
                    s.set(x, 0, 0, BotaniaFlowerBlocks.hopperhock);
                    s.set(x, 0, 1, Blocks.CHEST);
                    BlockPos at = s.at(-3, 0, 0);
                    ItemEntity e = new ItemEntity(s.level, at.getX() + .5, at.getY(), at.getZ() + .5, new ItemStack(Items.DIAMOND), 0, 0, 0);
                    s.level.addFreshEntity(e);
                    s.memo.put("objet", e);
                }, s -> {}, s -> ((ItemEntity) s.memo.get("objet")).isRemoved()),
                BenchCase.later("Botania : Orechid", 260, s -> {
                    // hors du Domaine, rien à changer : la fleur ne peut viser que l'intérieur
                    for (int x = 1; x <= 9; x++) {
                        for (int z = -5; z <= 5; z++) {
                            s.set(x, -1, z, Blocks.DIRT);
                        }
                    }
                    int x = s.from(-3);
                    s.set(x, -1, 0, Blocks.GRASS_BLOCK);
                    s.set(x, 0, 0, BotaniaFlowerBlocks.orechid);
                    ((FunctionalFlowerBlockEntity) s.level.getBlockEntity(s.at(x, 0, 0))).addMana(1_000_000);
                }, s -> {}, s -> floor(s, b -> !b.is(Blocks.STONE) && !b.is(Blocks.GRASS_BLOCK))));
    }
}
