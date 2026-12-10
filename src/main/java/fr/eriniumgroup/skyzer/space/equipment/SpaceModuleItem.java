package fr.eriniumgroup.skyzer.space.equipment;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

public class SpaceModuleItem extends Item {

    private final ModuleKind kind;

    public SpaceModuleItem(ModuleKind kind, Properties properties) {
        super(properties.stacksTo(1));
        this.kind = kind;
    }

    public static Optional<ModuleKind> kindOf(ItemStack stack) {
        return stack.getItem() instanceof SpaceModuleItem m ? Optional.of(m.kind) : Optional.empty();
    }
}
