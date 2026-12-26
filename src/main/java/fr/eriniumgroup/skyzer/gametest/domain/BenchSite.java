package fr.eriniumgroup.skyzer.gametest.domain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Un terrain d'essai loin de tout : une dalle de pierre à cheval sur la frontière est du territoire.
 * Abscisse {@code x} : 0 et moins à l'intérieur, 1 et plus au-dehors.
 */
final class BenchSite {

    private static final AtomicInteger NEXT = new AtomicInteger();
    private static final int Y = 120;

    final ServerLevel level;
    final BenchTerritory territory;
    final ServerPlayer owner;
    /** Celui qui agit : l'étranger, ou le propriétaire pour le témoin. */
    final ServerPlayer actor;
    final boolean stranger;
    final Map<String, Object> memo = new HashMap<>();
    private final BlockPos border;

    BenchSite(ServerLevel level, BenchTerritory territory, ServerPlayer owner, ServerPlayer actor) {
        this.level = level;
        this.territory = territory;
        this.owner = owner;
        this.actor = actor;
        this.stranger = actor != owner;
        int n = NEXT.getAndIncrement();
        this.border = new BlockPos((4000 + n % 32 * 12) * 16 - 1, Y, (4000 + n / 32 * 12) * 16 + 8);
        force(true);
        // le monde du pack est gardé d'un lancement à l'autre : ce que l'essai précédent a laissé fausserait celui-ci
        level.getEntities((Entity) null, area(), e -> !(e instanceof ServerPlayer)).forEach(Entity::discard);
        for (BlockPos p : BlockPos.betweenClosed(at(-14, -4, -8), at(14, 6, 8))) {
            if (!level.isEmptyBlock(p)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16 | 32);
            }
        }
        for (BlockPos p : BlockPos.betweenClosed(at(-12, -1, -5), at(9, -1, 5))) {
            level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        }
        territory.protect(owner, level, border.west(16));
    }

    private void force(boolean on) {
        ChunkPos c = new ChunkPos(border);
        for (int dx = -1; dx <= 2; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setChunkForced(c.x + dx, c.z + dz, on);
                if (on) {
                    level.getChunk(c.x + dx, c.z + dz);
                }
            }
        }
    }

    void close() {
        level.getEntities((Entity) null, area(), e -> !(e instanceof ServerPlayer)).forEach(Entity::discard);
        territory.release(owner, level, border.west(16));
        force(false);
    }

    AABB area() {
        return new AABB(at(-14, -8, -8), at(14, 14, 8));
    }

    BlockPos at(int x, int y, int z) {
        return border.offset(x, y, z);
    }

    /** Où une machine de l'acteur a sa place : dehors pour l'étranger, dedans pour le témoin. */
    int from(int x) {
        return stranger ? 1 : x;
    }

    void set(int x, int y, int z, Block b) {
        set(x, y, z, b.defaultBlockState());
    }

    void set(int x, int y, int z, BlockState s) {
        level.setBlockAndUpdate(at(x, y, z), s);
    }

    BlockState get(int x, int y, int z) {
        return level.getBlockState(at(x, y, z));
    }

    boolean is(int x, int y, int z, Block b) {
        return get(x, y, z).is(b);
    }

    <E extends Entity> E spawn(EntityType<E> type, double x, double y, double z) {
        E e = type.create(level);
        BlockPos o = at(0, 0, 0);
        e.moveTo(o.getX() + x + .5, o.getY() + y, o.getZ() + z + .5, 0, 0);
        level.addFreshEntity(e);
        return e;
    }

    /** L'acteur vient au-dessus de ce point et regarde vers le bas. */
    void stand(double x, double y, double z) {
        BlockPos o = at(0, 0, 0);
        actor.absMoveTo(o.getX() + x + .5, o.getY() + y, o.getZ() + z + .5, 0, 90);
        actor.setOldPosAndRot();
    }

    void hold(ItemStack stack) {
        actor.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    InteractionResult click(int x, int y, int z, Direction face) {
        BlockPos p = at(x, y, z);
        return actor.gameMode.useItemOn(actor, level, actor.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(p).relative(face, .5), face, p, false));
    }
}
