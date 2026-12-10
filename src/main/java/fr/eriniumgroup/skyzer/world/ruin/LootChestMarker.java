package fr.eriniumgroup.skyzer.world.ruin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;

/** Repère {@code loot_chest} : un coffre vanilla vide avec sa table de butin (Lootr le convertit s'il le reconnaît). */
final class LootChestMarker {

    private LootChestMarker() {}

    static void apply(WorldGenLevel level, BlockPos pos, Rotation rotation, CompoundTag data, RandomSource random) {
        ResourceLocation table = ResourceLocation.tryParse(data.getString("table"));
        if (table == null || data.getString("table").isEmpty()) {
            return;
        }
        Direction facing = Direction.byName(data.getString("facing"));
        if (facing == null || facing.getAxis().isVertical()) {
            facing = Direction.NORTH;
        }
        level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, rotation.rotate(facing)),
                Block.UPDATE_CLIENTS);
        if (level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest) {
            chest.setLootTable(table, random.nextLong());
        }
    }
}
