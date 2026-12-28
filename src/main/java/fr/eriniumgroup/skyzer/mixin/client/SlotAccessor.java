package fr.eriniumgroup.skyzer.mixin.client;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Les cases d'un écran web se rangent là où la page les veut ; ces positions n'existent que chez le client. */
@Mixin(Slot.class)
public interface SlotAccessor {

    @Mutable
    @Accessor("x")
    void skyzer$setX(int x);

    @Mutable
    @Accessor("y")
    void skyzer$setY(int y);
}
