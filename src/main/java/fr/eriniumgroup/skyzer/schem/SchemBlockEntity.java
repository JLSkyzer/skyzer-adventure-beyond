package fr.eriniumgroup.skyzer.schem;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** Bloc à données : position relative au coin du fichier, identifiant et NBT sans {@code Pos}/{@code Id}. */
public record SchemBlockEntity(BlockPos pos, String id, CompoundTag data) {}
