package fr.eriniumgroup.skyzer.mixin.bridge;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Electroblob's Wizardry Redux 0.8.12.1 : à chaque pile créée, il fabrique une pile neuve du même objet pour savoir s'il s'enchante. Un objet qui
 * lit ses propres données pour donner sa taille de pile (l'objet scripté de CustomNPCs) relance alors la même question, sans fin, et le jeu
 * s'arrête. La question déjà en cours pour cet objet répond non : seule la pile d'essai, jetée aussitôt, s'en passe.
 */
@Pseudo
@Mixin(targets = "com.binaris.wizardry.WizardryForgeEvents$ForgeBusEvents", remap = false)
public abstract class WizardryEnchantLoopMixin {

    @Unique
    private static final ThreadLocal<Set<Item>> skyzer$asking =
            ThreadLocal.withInitial(() -> Collections.newSetFromMap(new IdentityHashMap<>()));

    @WrapOperation(method = "attachCapabilityItem", remap = false, require = 0, at = @At(value = "INVOKE", remap = false,
            target = "Lcom/binaris/wizardry/api/content/util/RegistryUtils;isSafelyEnchantable(Lnet/minecraft/world/item/Item;)Z"))
    private static boolean skyzer$askOnce(Item item, Operation<Boolean> ask) {
        Set<Item> asking = skyzer$asking.get();
        if (!asking.add(item)) {
            return false;
        }
        try {
            return ask.call(item);
        } finally {
            asking.remove(item);
        }
    }
}
