package fr.eriniumgroup.skyzer.warehouse.rack;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Rack en main. Plein, il montre son contenu, ne s'empile pas et n'entre pas dans une boîte de Shulker. */
public final class RackItem extends BlockItem {

    private final RackTier tier;

    public RackItem(RackBlock block, Properties p) {
        super(block, p);
        this.tier = block.tier();
    }

    private static ListTag slots(ItemStack stack) {
        CompoundTag t = stack.getTagElement("BlockEntityTag");
        return t == null ? new ListTag() : t.getList("Slots", Tag.TAG_COMPOUND);
    }

    public static boolean hasContent(ItemStack stack) {
        return stack.getItem() instanceof RackItem && !slots(stack).isEmpty();
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return hasContent(stack) ? 1 : super.getMaxStackSize(stack);
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, level, lines, flag);
        lines.add(Texts.tr("warehouse.rack.capacity", tier.stacks()).withStyle(ChatFormatting.GRAY));
        for (Tag t : slots(stack)) {
            CompoundTag c = (CompoundTag) t;
            ItemKey k = ItemKey.load(c);
            if (k != null) {
                lines.add(Component.literal(String.format("%,d × ", c.getLong("Count"))).append(k.stack(1).getHoverName()).withStyle(ChatFormatting.GOLD));
            }
        }
    }
}
