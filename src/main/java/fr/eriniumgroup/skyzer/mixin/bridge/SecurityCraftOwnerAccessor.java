package fr.eriniumgroup.skyzer.mixin.bridge;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Propriétaire d'un bloc de SecurityCraft : son identifiant, en texte. */
@Pseudo
@Mixin(targets = "net.geforcemods.securitycraft.api.Owner", remap = false)
public interface SecurityCraftOwnerAccessor {

    @Accessor(value = "ownerUUID", remap = false)
    String skyzer$uuid();
}
