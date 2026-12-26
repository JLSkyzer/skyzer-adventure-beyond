package fr.eriniumgroup.skyzer.mixin.bridge;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import fr.eriniumgroup.skyzer.protection.guard.MachineScope;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import vazkii.botania.common.item.LaputaShardItem;

/** Botania : le premier bloc soulevé l'est au nom du joueur qui tient l'éclat. */
@Mixin(value = LaputaShardItem.class, remap = false)
public abstract class BotaniaLaputaUserMixin {

    @WrapMethod(method = {"useOn", "m_6225_"}, remap = false)
    private InteractionResult skyzer$remember(UseOnContext context, Operation<InteractionResult> original) {
        Object before = MachineScope.announce(context.getPlayer());
        try {
            return original.call(context);
        } finally {
            MachineScope.announce(before);
        }
    }
}
