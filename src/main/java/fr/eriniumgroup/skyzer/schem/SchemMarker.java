package fr.eriniumgroup.skyzer.schem;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** Repère posé par le mod dans {@code Metadata.SkyzerMarqueurs} (Arche, Pupitre, Sentinelles…). */
public record SchemMarker(String type, BlockPos pos, CompoundTag data) {}
