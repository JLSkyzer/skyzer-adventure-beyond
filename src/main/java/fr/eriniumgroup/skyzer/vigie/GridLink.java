package fr.eriniumgroup.skyzer.vigie;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.Nullable;

/** Lien d'une Vigie avec un réseau, sans type AE2 ; seule implémentation dans {@code compat.ae2}. Serveur seulement. */
public interface GridLink {

    /** La Vigie tourne dans le monde : créer le nœud. */
    void onFirstTick(VigieBlockEntity be);

    /** Chunk déchargé. */
    void onUnload();

    /** Bloc retiré. */
    void onRemoved();

    void save(CompoundTag tag);

    /** Toujours avant {@link #onFirstTick}. */
    void load(CompoundTag tag);

    void setOwner(ServerPlayer p);

    <T> LazyOptional<T> capability(Capability<T> cap, @Nullable Direction side);

    StockSource stock();
}
