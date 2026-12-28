package fr.eriniumgroup.skyzer.protection.guard;

import net.minecraft.nbt.CompoundTag;

import javax.annotation.Nullable;

/** Porté par les engins de Create : d'où ils sortent, écrit une fois à l'assemblage et enregistré avec eux. */
public interface EngineOrigin {

    /** {@code null} : inconnu, l'engin n'a alors de droits nulle part. */
    @Nullable
    CompoundTag skyzer$origin();
}
