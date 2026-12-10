package fr.eriniumgroup.skyzer.vigie;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** Un objet du réseau et sa quantité. Le NBT est celui du réseau : ne jamais le modifier sans le copier. */
public record StockEntry(ResourceLocation item, Optional<CompoundTag> nbt, long count) {}
