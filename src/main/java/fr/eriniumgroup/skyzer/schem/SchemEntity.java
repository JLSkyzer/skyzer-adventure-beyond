package fr.eriniumgroup.skyzer.schem;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/** Entité du fichier : position relative au coin du fichier. */
public record SchemEntity(Vec3 pos, String id, CompoundTag data) {}
